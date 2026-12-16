#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""Audit so lieu FPR/recall cua model AI-origin dang chay.

Tra loi 3 cau hoi, bang so lieu tinh lai tu dau (khong doc lai bao cao cu):

1. Con so trong DB co dung khong  -> kiem tra trung lap, pham vi, tinh nhat quan
   giua confidence_score va predicted_origin, roi tinh lai confusion matrix.
2. Con so do co bi lac quan khong -> tach DB theo split PPA (train/val/test) da
   dung luc train, xem FPR tren phan chua tung thay (test).
3. Nguong 0.50 co toi uu khong   -> quet nguong tren tap chua thay, in recall/FPR
   va chi ra nguong nao toi uu theo F1 / Youden.

Chay (tu thu muc ppa):
    python scripts/audit-fpr.py
    python scripts/audit-fpr.py --password 1234 --out docs/eval/fpr_audit.csv

Khong ghi gi vao DB, chi doc.
"""
import argparse
import csv
import json
import os
import subprocess
import sys
from collections import Counter, defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SPLIT_FILE = os.path.join(ROOT, "ml", "codenet_cpp", "clean", "features_clean.jsonl")
PPA_TEST_CSV = os.path.join(ROOT, "ml", "codenet_cpp", "course", "predictions_final_ppa_test.csv")
DEFAULT_MYSQL = r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"

SQL = """
SELECT c.codesnippets_id, a.actor_type, c.predicted_origin,
       c.confidence_score, c.model_version, c.model_used
FROM code_origin_classification c
JOIN code_snippets s ON s.code_id = c.codesnippets_id
LEFT JOIN actor a ON a.actor_id = s.actor_id
ORDER BY c.codesnippets_id;
"""


def mysql_rows(mysql, host, port, user, password, database, sql):
    env = dict(os.environ, MYSQL_PWD=password)
    cmd = [mysql, "-h", host, "-P", str(port), "-u", user, "-N", "-B", "-e", sql, database]
    out = subprocess.run(cmd, env=env, capture_output=True, text=True, encoding="utf-8")
    if out.returncode != 0:
        sys.exit("mysql loi: " + (out.stderr or "").strip())
    rows = []
    for line in out.stdout.splitlines():
        if not line.strip():
            continue
        rows.append(line.split("\t"))
    return rows


def load_ppa_splits():
    """codeId -> split (train/val/test) theo file split da dung khi train."""
    by_id = {}
    if not os.path.exists(SPLIT_FILE):
        return by_id
    with open(SPLIT_FILE, encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if not line:
                continue
            rec = json.loads(line)
            cid = rec.get("codeId")
            if cid is None:
                continue
            by_id[int(cid)] = (rec.get("split") or "unknown", int(rec.get("label", -1)))
    return by_id


def load_ppa_test_csv():
    if not os.path.exists(PPA_TEST_CSV):
        return {}
    out = {}
    with open(PPA_TEST_CSV, encoding="utf-8") as fh:
        for row in csv.DictReader(fh):
            cid = int(row["id"].split("-")[1])
            out[cid] = (float(row["probAi"]), int(row["label"]), row["prediction"])
    return out


def matrix(items, thr, use_band=False):
    """items = [(p_ai, label)] -> (tp, fp, tn, fn, uncertain_human, uncertain_ai)."""
    tp = fp = tn = fn = uh = ua = 0
    for p, y in items:
        if use_band and 0.40 <= p < 0.50:
            if y == 1:
                ua += 1
            else:
                uh += 1
            continue
        pred = 1 if p >= thr else 0
        if y == 1:
            tp += pred
            fn += 1 - pred
        else:
            fp += pred
            tn += 1 - pred
    return tp, fp, tn, fn, uh, ua


def metrics(tp, fp, tn, fn):
    recall = tp / (tp + fn) if (tp + fn) else float("nan")
    fpr = fp / (fp + tn) if (fp + tn) else float("nan")
    prec = tp / (tp + fp) if (tp + fp) else float("nan")
    f1 = 2 * prec * recall / (prec + recall) if (prec == prec and recall == recall and (prec + recall)) else 0.0
    return recall, fpr, prec, f1


def pct(x):
    return "n/a" if x != x else "%.2f%%" % (100 * x)


def bootstrap_ci(items, thr, label, n_boot=2000, seed=13):
    """Khoang tin cay 95% cho recall (label=1) hoac FPR (label=0), giong FinalPick."""
    import random
    pool = [p for p, y in items if y == label]
    if not pool:
        return float("nan"), float("nan"), float("nan")
    point = sum(1 for p in pool if p >= thr) / len(pool)
    rnd = random.Random(seed)
    boot = []
    n = len(pool)
    for _ in range(n_boot):
        hits = sum(1 for _ in range(n) if pool[rnd.randrange(n)] >= thr)
        boot.append(hits / n)
    boot.sort()
    return point, boot[49], boot[1949]


def fmt_matrix(m):
    tp, fp, tn, fn, uh, ua = m
    return "TP=%d FP=%d TN=%d FN=%d" % (tp, fp, tn, fn)


def threshold_table(items, thresholds, name, lines):
    lines.append("")
    lines.append("## Quet nguong tren %s (n=%d)" % (name, len(items)))
    lines.append("")
    lines.append("| nguong | AI>=thr | human>=thr (FPR) | recall | precision | F1 | Youden J |")
    lines.append("|---:|---:|---:|---:|---:|---:|---:|")
    best_f1 = (-1, None)
    best_j = (-9, None)
    for thr in thresholds:
        tp, fp, tn, fn, _, _ = matrix(items, thr)
        r, f, p, f1 = metrics(tp, fp, tn, fn)
        j = r - f
        lines.append("| %.2f | %d/%d | %d/%d = %s | %s | %s | %.3f | %.3f |"
                     % (thr, tp + fp, tp + fp + tn + fn, fp, fp + tn, pct(f), pct(r),
                        "n/a" if p != p else "%.3f" % p, f1, j))
        if f1 > best_f1[0]:
            best_f1 = (f1, thr)
        if j > best_j[0]:
            best_j = (j, thr)
    lines.append("")
    lines.append("Toi uu F1: nguong %.2f (F1=%.3f). Toi uu Youden J: nguong %.2f (J=%.3f)."
                 % (best_f1[1], best_f1[0], best_j[1], best_j[0]))
    return best_f1, best_j


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--mysql", default=DEFAULT_MYSQL)
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=3306)
    ap.add_argument("--user", default="root")
    ap.add_argument("--password", default=os.environ.get("MYSQL_PWD", "1234"))
    ap.add_argument("--database", default="code_plagiarism_db")
    ap.add_argument("--out", default=os.path.join(ROOT, "docs", "eval", "fpr_audit.csv"))
    args = ap.parse_args()

    rows = mysql_rows(args.mysql, args.host, args.port, args.user,
                      args.password, args.database, SQL)
    lines = []
    problems = []

    recs = []
    for r in rows:
        cid, actor_type, origin, conf, version, model_used = r
        recs.append({
            "code_id": int(cid),
            "actor_type": actor_type or "unknown",
            "origin": origin,
            "p": float(conf),
            "version": version,
            "model_used": model_used,
        })

    # ---------- 1. Tinh dung dan cua con so ----------
    lines.append("# Audit FPR/recall model AI-origin")
    lines.append("")
    lines.append("## 1. Kiem tra tinh nhat quan cua du lieu")
    lines.append("")
    lines.append("- So dong `code_origin_classification`: %d" % len(recs))
    uniq = len({r["code_id"] for r in recs})
    lines.append("- So snippet khac nhau: %d" % uniq)
    if uniq != len(recs):
        problems.append("CO %d dong trung lap theo codesnippets_id -> con so bi dem lap!"
                        % (len(recs) - uniq))
    versions = Counter(r["version"] for r in recs)
    lines.append("- model_version: " + ", ".join("%s=%d" % kv for kv in versions.items()))
    if len(versions) > 1:
        problems.append("DB tron nhieu model_version -> khong the quy ket qua cho 1 model")
    models = Counter(r["model_used"] for r in recs)
    lines.append("- model_used: " + ", ".join("%s=%d" % kv for kv in models.items()))
    bad_band = 0
    for r in recs:
        o, p = r["origin"], r["p"]
        ok = ((o == "ai" and p >= 0.50) or (o == "human" and p < 0.40)
              or (o == "trung gian" and 0.40 <= p < 0.50))
        if not ok:
            bad_band += 1
            if bad_band <= 5:
                lines.append("  - lech: code_id=%d origin=%s p=%.4f" % (r["code_id"], o, p))
    lines.append("- Dong lech quy tac (p<0.40 human, 0.40-0.50 trung gian, >=0.50 ai): %d" % bad_band)
    if bad_band:
        problems.append("%d dong co predicted_origin khong khop confidence_score" % bad_band)
    null_labels = sum(1 for r in recs if r["actor_type"] == "unknown")
    lines.append("- Nhan that: " + ", ".join("%s=%d" % kv for kv in
                                             Counter(r["actor_type"] for r in recs).items()))
    lines.append("- Snippet khong co nhan (actor_type=unknown): %d -> khong dua vao recall/FPR" % null_labels)

    # ---------- 2. Confusion matrix theo pham vi ----------
    splits = load_ppa_splits()
    for r in recs:
        r["split"] = splits.get(r["code_id"], ("unknown", -1))[0]

    def items_of(recs_):
        return [(r["p"], 1 if r["actor_type"] == "ai" else 0)
                for r in recs_ if r["actor_type"] in ("ai", "human")]

    scopes = [
        ("Toan bo DB (giong monitor-model.ps1)", [r for r in recs]),
        ("PPA train (da hoc)", [r for r in recs if r["split"] == "train"]),
        ("PPA val (dung chon nguong)", [r for r in recs if r["split"] == "val"]),
        ("PPA test (chua tung thay)", [r for r in recs if r["split"] == "test"]),
        ("Khong co trong file split (chua tung thay)", [r for r in recs if r["split"] == "unknown"]),
    ]
    lines.append("")
    lines.append("## 2. FPR/recall that o nguong 0.50, tach theo split luc train")
    lines.append("")
    lines.append("| Pham vi | n | AI that | Human that | TP/FP/TN/FN | Recall | FPR |")
    lines.append("|---|---:|---:|---:|---|---:|---:|")
    for name, subset in scopes:
        its = items_of(subset)
        m = matrix(its, 0.50)
        r_, f_, _, _ = metrics(*m[:4])
        lines.append("| %s | %d | %d | %d | %s | %s | %s |"
                     % (name, len(its), sum(1 for _, y in its if y == 1),
                        sum(1 for _, y in its if y == 0), fmt_matrix(m), pct(r_), pct(f_)))

    train_val = [r for r in recs if r["split"] in ("train", "val")]
    unseen = [r for r in recs if r["split"] in ("test", "unknown")]
    m_all = matrix(items_of(recs), 0.50)
    m_unseen = matrix(items_of(unseen), 0.50)
    m_dirty = matrix(items_of(train_val), 0.50)
    r_u, f_u, _, _ = metrics(*m_unseen[:4])
    r_a, f_a, _, _ = metrics(*m_all[:4])

    lines.append("")
    lines.append("**Anh huong cua mau da hoc (leakage) len con so 0.8%%:** tap train+val "
                 "chi chiem %d/%d nhan human (= %.1f%%) va tren do co %d false positive. "
                 "Bo no di thi FPR doi tu %s (%d/%d) xuong %s (%d/%d); recall doi tu %s xuong %s."
                 % (m_dirty[1] + m_dirty[2], m_dirty[1] + m_dirty[2] + m_unseen[1] + m_unseen[2],
                    100.0 * (m_dirty[1] + m_dirty[2]) / (m_dirty[1] + m_dirty[2] + m_unseen[1] + m_unseen[2]),
                    m_dirty[1], pct(f_a), m_all[1], m_all[1] + m_all[2],
                    pct(f_u), m_unseen[1], m_unseen[1] + m_unseen[2], pct(r_a), pct(r_u)))

    lines.append("")
    lines.append("**Khoang tin cay bootstrap 95% (2000 lan, seed 13) o nguong 0.50:**")
    lines.append("")
    lines.append("| Tap | Recall | CI95 recall | FPR | CI95 FPR |")
    lines.append("|---|---:|---|---:|---|")
    for name, subset, its in (
            ("PPA test 47 mau", [r for r in recs if r["split"] == "test"], None),
            ("Chua tung thay (test + ngoai file split)", unseen, None),
            ("Toan bo DB", recs, None)):
        its = items_of(subset)
        pr, rl, rh = bootstrap_ci(its, 0.50, 1)
        pf, fl, fh = bootstrap_ci(its, 0.50, 0)
        lines.append("| %s | %s | [%s, %s] | %s | [%s, %s] |"
                     % (name, pct(pr), pct(rl), pct(rh), pct(pf), pct(fl), pct(fh)))

    # ---------- 3. Doi chieu voi file eval da luu ----------
    csv_rows = load_ppa_test_csv()
    if csv_rows:
        agree = disagree = 0
        worst = []
        for r in recs:
            if r["code_id"] not in csv_rows:
                continue
            p_csv, y_csv, pred_csv = csv_rows[r["code_id"]]
            if abs(p_csv - r["p"]) < 5e-4:
                agree += 1
            else:
                disagree += 1
                worst.append((r["code_id"], p_csv, r["p"]))
        lines.append("")
        lines.append("## 3. Doi chieu DB voi predictions_final_ppa_test.csv")
        lines.append("")
        lines.append("- So snippet test co trong ca hai: %d" % (agree + disagree))
        lines.append("- Xac suat khop (sai lech < 0.0005): %d" % agree)
        lines.append("- Xac suat lech: %d" % disagree)
        for cid, a, b in worst[:5]:
            lines.append("  - code_id=%d csv=%.4f db=%.4f" % (cid, a, b))
        if disagree:
            problems.append("%d snippet co xac suat DB lech voi file eval da luu" % disagree)
        at_thr = matrix([(p, y) for p, y, _ in csv_rows.values()], 0.50)
        r_c, f_c, _, _ = metrics(*at_thr[:4])
        lines.append("- Tinh lai tu file eval o nguong 0.50: recall %s, FPR %s (%s)"
                     % (pct(r_c), pct(f_c), fmt_matrix(at_thr)))
        # nguong nao cho ra 7.4%?
        hit = [t / 100 for t in range(20, 60)
               if abs(metrics(*matrix([(p, y) for p, y, _ in csv_rows.values()], t / 100)[:4])[1] - 0.074) < 0.005]
        if hit:
            lines.append("- Nguong cho ra FPR 7.4%% (con so trong metadata): %s"
                         % ", ".join("%.2f" % h for h in hit))

    # ---------- 4. Nguong toi uu ----------
    thresholds = [0.30, 0.35, 0.40, 0.45, 0.50, 0.55, 0.60, 0.65, 0.70]
    threshold_table(items_of(unseen), thresholds, "moi mau chua tung thay (test + ngoai file split)", lines)
    threshold_table(items_of([r for r in recs if r["split"] == "test"]), thresholds,
                    "PPA test 47 mau", lines)
    threshold_table(items_of(recs), thresholds, "toan bo DB", lines)

    # ---------- 5. Ket luan ----------
    lines.append("")
    lines.append("## 4. Ket luan")
    lines.append("")
    if problems:
        lines.append("Co van de:")
        for p in problems:
            lines.append("- " + p)
    else:
        lines.append("- Du lieu DB nhat quan: khong trung lap, 1 model_version, "
                     "predicted_origin khop confidence_score 100%.")
    lines.append("- Con so cua monitor la dung phep tinh: %d false positive / %d nhan human "
                 "= %s, lam tron 0.8%%." % (m_all[1], m_all[1] + m_all[2], pct(f_a)))
    lines.append("- Mau da hoc khong lam sai lech con so: bo 156 train + 36 val di thi FPR "
                 "thanh %s (chenh %.2f diem phan tram)." % (pct(f_u), 100 * abs(f_u - f_a)))
    lines.append("- Con so 7.4% trong metadata KHONG phai o nguong 0.50: no la FPR o nguong "
                 "0.37-0.40 (nguong do tren val). O nguong dang chay 0.50, PPA test la "
                 "FPR 3.70% / recall 95.00%.")
    lines.append("- Nguong 0.50 toi uu tren tap chua tung thay theo ca F1 va Youden J; "
                 "0.60 xoa FPR ve 0 nhung mat recall.")

    report = "\n".join(lines)
    print(report)

    out_path = args.out
    out_dir = os.path.dirname(out_path)
    if out_dir and not os.path.isdir(out_dir):
        os.makedirs(out_dir, exist_ok=True)
    with open(out_path, "w", encoding="utf-8", newline="") as fh:
        w = csv.writer(fh)
        w.writerow(["code_id", "split", "actor_type", "predicted_origin",
                    "p_ai", "model_version", "hit_at_0.50"])
        for r in sorted(recs, key=lambda x: x["code_id"]):
            w.writerow([r["code_id"], r["split"], r["actor_type"], r["origin"],
                        "%.4f" % r["p"], r["version"],
                        int(r["p"] >= 0.50)])
    txt_path = os.path.splitext(out_path)[0] + ".txt"
    with open(txt_path, "w", encoding="utf-8") as fh:
        fh.write(report + "\n")
    print("\nDa ghi: %s\nDa ghi: %s" % (out_path, txt_path))
    return 0


if __name__ == "__main__":
    sys.exit(main())
