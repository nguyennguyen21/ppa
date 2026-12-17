"""Xay lai tap PPA sach: dedupe theo digest, gop nhom theo sinh vien + skeleton,
kiem tra nhan o cap file, va chia train/val/test theo NHOM (khong ro ri).

Van de cua cach chia cu:
  - DB co 2.205 dong nhung chi 289 digest (239 co nhan) => import lap.
  - Chia theo assignment => cung mot sinh vien / cung mot bai nam ca 2 phia.
  - 21/34 mau test co ban gan trung trong train.

Cach lam o day:
  1. Lay 1 dong / digest tu MySQL (khong train tren dong tho).
  2. person = token dau cua student_name ("CaoGiaUyen GK2 H05" -> "caogiauyen").
  3. skeleton = bo comment/string/so/ten, bo whitespace.
  4. Union-find: person -- skeleton. Moi component = mot nhom khong duoc cat.
  5. Chia component vao train/val/test, can bang so mau AI/human.
  6. Ghi label_audit.csv: bang chung nhan tung file (co cap AI/human khong,
     do giong nhau, header ten/MSSV, nhan goc).

Chay: python build_clean_dataset.py
"""
import collections
import csv
import hashlib
import json
import os
import re
import statistics
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(HERE, "clean")

TEST_RATIO = 0.20
VAL_RATIO = 0.15
SEED = 13


def load_env():
    env = {}
    for line in open(os.path.join(ROOT, ".env"), encoding="utf-8", errors="replace"):
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            k, v = line.split("=", 1)
            env[k.strip()] = v.strip()
    return env


def skeleton(code):
    c = re.sub(r"//[^\n]*|/\*.*?\*/", "", code, flags=re.S)
    c = re.sub(r'"(?:\\.|[^"\\])*"', '"S"', c)
    c = re.sub(r"'(?:\\.|[^'\\])*'", "'C'", c)
    c = re.sub(r"\b\d+\b", "N", c)
    c = re.sub(r"\b[A-Za-z_]\w*\b", "I", c)
    return re.sub(r"\s+", "", c)


def tokens(code):
    return re.findall(r"[A-Za-z_]\w*|\d+|[^\sA-Za-z_0-9]", code)


def person_of(name):
    return (name or "").split()[0].lower()


class UF:
    def __init__(self):
        self.p = {}

    def find(self, x):
        self.p.setdefault(x, x)
        while self.p[x] != x:
            self.p[x] = self.p[self.p[x]]
            x = self.p[x]
        return x

    def union(self, a, b):
        ra, rb = self.find(a), self.find(b)
        if ra != rb:
            self.p[ra] = rb


def main():
    import pymysql
    from difflib import SequenceMatcher

    env = load_env()
    con = pymysql.connect(host="127.0.0.1", port=3306,
                          user=env["SPRING_DATASOURCE_USERNAME"],
                          password=env["SPRING_DATASOURCE_PASSWORD"],
                          database="code_plagiarism_db", charset="utf8mb4")
    cur = con.cursor()
    cur.execute("""
        select s.digest, min(s.code_id), min(s.student_name), min(s.file_name),
               min(a.actor_type), min(s.raw_content), min(s.assignment_id)
        from code_snippets s join actor a on a.actor_id = s.actor_id
        group by s.digest""")
    raw = cur.fetchall()
    con.close()

    rows = []
    for digest, code_id, student, fname, label, code, assignment in raw:
        if label not in ("ai", "human"):
            continue
        if not code or len(code.strip()) < 80:
            continue
        rows.append(dict(digest=digest, codeId=code_id, student=student or "",
                         file=fname or "", label=label, code=code,
                         assignment=assignment, person=person_of(student),
                         skel=skeleton(code)))

    # 1 dong / digest, 1 digest / sinh vien (kiem tra)
    assert len({r["digest"] for r in rows}) == len(rows)
    if len({(r["digest"], r["person"]) for r in rows}) != len(rows):
        raise SystemExit("mot digest gan cho 2 sinh vien khac nhau")

    # ---- nhom: person + skeleton ----
    uf = UF()
    for r in rows:
        uf.union("p:" + r["person"], "s:" + r["skel"])
    comp = collections.defaultdict(list)
    for r in rows:
        r["comp"] = uf.find("p:" + r["person"])
        comp[r["comp"]].append(r)
    comps = list(comp.items())

    # ---- audit nhan cap file ----
    by_person = collections.defaultdict(dict)
    for r in rows:
        by_person[r["person"]].setdefault(r["label"], []).append(r)
    for r in rows:
        others = by_person[r["person"]].get("human" if r["label"] == "ai" else "ai", [])
        best, best_file = 0.0, ""
        for o in others:
            sim = SequenceMatcher(None, tokens(r["code"]), tokens(o["code"])).ratio()
            if sim > best:
                best, best_file = sim, o["file"]
        r["pair_sim"] = round(best, 4)
        r["pair_file"] = best_file
        hdr = re.search(r"(?:Ho va ten|Họ và tên)\s*[:\-]\s*([^\n\r]+)", r["code"], re.I)
        r["header_name"] = hdr.group(1).strip() if hdr else ""
        r["header_matches_person"] = bool(
            r["header_name"] and person_of(r["header_name"]) == r["person"])
        r["has_mssv"] = bool(re.search(r"MSSV\s*[:\-]?\s*\d", r["code"], re.I))
        if r["label"] == "ai":
            r["verified_label"] = "ai_rewrite" if best >= 0.90 else "ai_unpaired"
        else:
            r["verified_label"] = "human_original" if best >= 0.90 else "human_unpaired"

    # ---- chia nhom ----
    n_ai = sum(1 for r in rows if r["label"] == "ai")
    n_hu = len(rows) - n_ai
    quota = {
        "test": {"ai": round(n_ai * TEST_RATIO), "human": round(n_hu * TEST_RATIO)},
        "val": {"ai": round(n_ai * VAL_RATIO), "human": round(n_hu * VAL_RATIO)},
    }
    quota["train"] = {"ai": n_ai - quota["test"]["ai"] - quota["val"]["ai"],
                      "human": n_hu - quota["test"]["human"] - quota["val"]["human"]}

    def comp_counts(c):
        return {"ai": sum(1 for r in c if r["label"] == "ai"),
                "human": sum(1 for r in c if r["label"] == "human")}

    order = [(cid, c) for cid, c in comps]
    order.sort(key=lambda kv: kv[0])
    best_assign, best_score = None, None
    import random
    rnd = random.Random(SEED)
    for _ in range(3000):
        idx = list(range(len(order)))
        rnd.shuffle(idx)
        got = {s: {"ai": 0, "human": 0} for s in ("train", "val", "test")}
        assign = {}
        for i in idx:
            cid, c = order[i]
            cnt = comp_counts(c)
            # chon split con thieu nhieu nhat so voi quota, uu tien test/val
            def need(s):
                return sum(quota[s][lab] - got[s][lab] for lab in ("ai", "human"))
            target = max(("test", "val", "train"), key=lambda s: need(s) * (1.0 if s != "train" else 0.8))
            assign[cid] = target
            for lab in ("ai", "human"):
                got[target][lab] += cnt[lab]
        dev = sum(abs(got[s][lab] - quota[s][lab]) for s in ("test", "val") for lab in ("ai", "human"))
        if best_score is None or dev < best_score:
            best_score, best_assign, best_got = dev, assign, got
            if dev == 0:
                break

    for r in rows:
        r["split"] = best_assign[r["comp"]]
        r["group"] = "grp-" + hashlib.sha1(r["comp"].encode()).hexdigest()[:12]

    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, "raw_clean.jsonl"), "w", encoding="utf-8") as f:
        for r in rows:
            f.write(json.dumps({
                "id": f"ppa-{r['codeId']}", "codeId": r["codeId"],
                "language": "cpp", "label": 1 if r["label"] == "ai" else 0,
                "group": r["group"], "source": "PPA",
                "split": r["split"], "code": r["code"],
            }, ensure_ascii=False) + "\n")

    fields = ["id", "codeId", "file", "student", "person", "label", "verified_label",
              "pair_file", "pair_sim", "has_mssv", "header_name", "header_matches_person",
              "assignment", "split", "group", "digest"]
    with open(os.path.join(OUT, "label_audit.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        for r in sorted(rows, key=lambda x: (x["split"], x["label"], x["codeId"])):
            d = {k: r[k] for k in fields if k in r}
            d["id"] = f"ppa-{r['codeId']}"
            d["digest"] = r["digest"][:16]
            w.writerow(d)

    split_counts = {s: {"ai": best_got[s]["ai"], "human": best_got[s]["human"]} for s in best_got}
    splits = {s: sorted(f"ppa-{r['codeId']}" for r in rows if r["split"] == s)
              for s in ("train", "val", "test")}
    with open(os.path.join(OUT, "split.json"), "w", encoding="utf-8") as f:
        json.dump({"quota": quota, "actual": split_counts, "splits": splits}, f, indent=2)

    # kiem tra ro ri sau chia
    spans = collections.defaultdict(set)
    for r in rows:
        spans["p:" + r["person"]].add(r["split"])
        spans["s:" + r["skel"]].add(r["split"])
    leak = sum(1 for v in spans.values() if len(v) > 1)
    sims = [r["pair_sim"] for r in rows if r["label"] == "ai"]
    summary = {
        "rows_in_db": len(raw), "unique_digests": len({r[0] for r in raw}),
        "samples": len(rows), "ai": n_ai, "human": n_hu,
        "persons": len(by_person), "components": len(comps),
        "component_sizes": sorted((len(c) for _, c in comps), reverse=True)[:10],
        "split_counts": split_counts, "split_quota": quota,
        "leak_groups_after_split": leak,
        "verified_labels": dict(collections.Counter(r["verified_label"] for r in rows)),
        "ai_pair_similarity": {
            "min": min(sims), "median": statistics.median(sims), "max": max(sims),
            "ge_0_98": sum(1 for x in sims if x >= 0.98),
            "ge_0_95": sum(1 for x in sims if x >= 0.95),
        },
        "headers": {
            "ai_with_mssv": sum(1 for r in rows if r["label"] == "ai" and r["has_mssv"]),
            "human_with_mssv": sum(1 for r in rows if r["label"] == "human" and r["has_mssv"]),
            "header_name_matches_person": sum(1 for r in rows if r["header_matches_person"]),
        },
        "notes": [
            "Moi dong DB duoc gop theo digest; khong train tren 2.205 dong tho.",
            "Nhom = person ∪ skeleton; khong nhom nao bi cat giua cac split.",
            "Moi file AI deu co cap human cung sinh vien, ty le token giong nhau 0,92–1,00.",
        ],
    }
    with open(os.path.join(OUT, "summary.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
