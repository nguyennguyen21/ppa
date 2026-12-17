#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
PPA x CodeNet - Buoc 1: chuan bi du lieu.

- Chi lay bai C/C++ tu bo Project_CodeNet (parquet) lam lop "human".
- Xuat raw code cua 239 mau PPA dang co trong DB de tinh lai feature.
- Loc / dedupe / danh dau mau nghi van (quarantine) - KHONG xoa du lieu goc.

Khong sua file nao cua he thong; chi doc DB + parquet va ghi vao out/.
"""
import argparse, hashlib, json, os, re, sys, textwrap

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "out")
DEFAULT_PARQUET = "C:/Users/khain/OneDrive/Desktop/Data_code_url_internet/ibm-project-codenet/data/*.parquet"


def norm_ws(code: str) -> str:
    code = code.replace("\r\n", "\n").replace("\r", "\n")
    lines = [ln.rstrip() for ln in code.split("\n")]
    out, blank_run = [], 0
    for ln in lines:
        if not ln.strip():
            blank_run += 1
            if blank_run > 1:
                continue
        else:
            blank_run = 0
        out.append(ln)
    return "\n".join(out).strip() + "\n"


def skeleton(code: str) -> str:
    """Bo comment/string/ten bien/so -> hash cau truc, de phat hien near-duplicate."""
    s = norm_ws(code)
    s = re.sub(r"/\*.*?\*/", " ", s, flags=re.S)
    s = re.sub(r"//[^\n]*", " ", s)
    s = re.sub(r'"(?:\\.|[^"\\])*"', '""', s)
    s = re.sub(r"'(?:\\.|[^'\\])*'", "''", s)
    s = re.sub(r"\b\d+(?:\.\d+)?[uUlLfF]*\b", "0", s)
    s = re.sub(r"\b[A-Za-z_]\w*\b", "ID", s)
    s = re.sub(r"\s+", "", s)
    return hashlib.sha1(s.encode("utf-8")).hexdigest()


PY_MARKERS = re.compile(r"(?m)^\s*(def|import|from)\s+\w|print\(|elif |self\.|__init__|lambda ")
JAVA_MARKERS = re.compile(r"public\s+(final\s+)?class|import\s+java\.|System\.out|Scanner\s+sc")
CS_MARKERS = re.compile(r"using\s+System|Console\.(Write|Read)|namespace\s+\w+\s*\{")
OTHER_MARKERS = re.compile(r"<\?php|fn\s+main\s*\(|package\s+main\b|puts\s+\"|end\s*$|fun\s+main|#include\s*<iostream>\s*\n\s*import", re.M)

INPUT_API = re.compile(r"\b(cin|scanf|getline|fgets|getchar|read\s*\(|freopen|stdin|istream)\b")
PRINT_API = re.compile(r"\b(printf|puts|cout|fputs|fwrite|putchar)\b")


def is_c_cpp(code: str):
    if not code or len(code) < 80 or len(code) > 40000:
        return False, "length"
    if "\ufffd" in code or "\x00" in code:
        return False, "encoding"
    if not re.search(r"#\s*include|#\s*define", code):
        # khong co preprocessor => gan nhu khong phai C/C++ nop bai
        return False, "no_preprocessor"
    if PY_MARKERS.search(code) or JAVA_MARKERS.search(code) or CS_MARKERS.search(code) \
            or re.search(r"<\?php|fn\s+main\s*\(|package\s+main\b|fun\s+main|puts\s+\"", code):
        return False, "other_language"
    if not re.search(r"\b(int|void|long|char|double|float|bool|auto|short|unsigned)\b", code):
        return False, "no_types"
    if not re.search(r"\bmain\s*\(", code) and not re.search(r"\b(int|void|long)\s+\w+\s*\([^;]*\)\s*\{", code):
        return False, "no_function"
    return True, "ok"


def brace_balance(code: str) -> int:
    """Dem lech {} (bo qua string/comment - xap xi)."""
    s = re.sub(r"/\*.*?\*/", " ", code, flags=re.S)
    s = re.sub(r"//[^\n]*", " ", s)
    s = re.sub(r'"(?:\\.|[^"\\])*"', '""', s)
    s = re.sub(r"'(?:\\.|[^'\\])*'", "''", s)
    return s.count("{") - s.count("}")


def hardcoded(code: str) -> bool:
    """Code khong doc input nhung in chuoi dai -> nghi in cung dap an."""
    if INPUT_API.search(code):
        return False
    if not PRINT_API.search(code):
        return False
    return any(len(m.group(0)) >= 12 for m in re.finditer(r'"(?:\\.|[^"\\])*"', code))


def read_parquet(path, limit, seed, years):
    import duckdb
    con = duckdb.connect()
    con.sql("set threads=4")
    where = " or ".join([f"Date = {y}" for y in years]) if years else "1=1"
    # Sample truoc cho nhanh (6,37M dong), sau do loc C/C++ + chat luong.
    df = con.sql(f"""
        select Date, Text from (
            select Date, Text from '{path}' using sample {limit} rows (reservoir, {seed})
        )
        where ({where})
          and Text like '%#include%'
          and length(Text) between 80 and 40000
    """).df()
    return list(df.itertuples(index=False, name=None))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--parquet", default=DEFAULT_PARQUET)
    ap.add_argument("--limit", type=int, default=60000, help="so dong lay tu parquet de loc")
    ap.add_argument("--keep", type=int, default=1500, help="so mau CodeNet giu lai")
    ap.add_argument("--seed", type=int, default=42)
    args = ap.parse_args()

    os.makedirs(OUT, exist_ok=True)

    # ---------- 1. PPA: lay raw_content tu MySQL ----------
    import pymysql
    env = {}
    env_path = os.path.abspath(os.path.join(HERE, "..", "..", ".env"))
    for line in open(env_path, encoding="utf-8", errors="replace"):
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            k, v = line.split("=", 1)
            env[k.strip()] = v.strip()
    d = json.load(open(os.path.join(HERE, "..", "..", "presentation", "Data", "data.json"), encoding="utf-8"))
    meta = {int(x["codeId"]): x for x in d}
    manifest = json.load(open(os.path.join(HERE, "..", "..", "presentation", "Data",
                                           "split_manifest.json"), encoding="utf-8"))
    split_of = {int(c): "train" for c in manifest["trainCodeIds"]}
    split_of.update({int(c): "test" for c in manifest["testCodeIds"]})
    con = pymysql.connect(host="127.0.0.1", port=3306, user=env["SPRING_DATASOURCE_USERNAME"],
                          password=env["SPRING_DATASOURCE_PASSWORD"], database="code_plagiarism_db",
                          charset="utf8mb4")
    cur = con.cursor()
    cur.execute("select code_id, raw_content, assignment_id, actor_id, language from code_snippets")
    rows = {r[0]: r for r in cur.fetchall()}
    missing = [i for i in meta if i not in rows or not rows[i][1]]
    ppa = []
    for cid, m in meta.items():
        r = rows.get(cid)
        if not r or not r[1]:
            continue
        code = r[1]
        ppa.append({
            "id": f"ppa-{cid}", "codeId": cid, "language": r[4] or "cpp",
            "label": int(m["label"]), "group": str(r[2] or m.get("assignmentId") or f"code-{cid}"),
            "actor": r[3], "source": "PPA", "code": code,
            "split": split_of.get(cid),
            "hash": hashlib.sha256(norm_ws(code).encode()).hexdigest(),
            "skeleton": skeleton(code),
        })
    with open(os.path.join(OUT, "ppa_raw.jsonl"), "w", encoding="utf-8") as f:
        for x in ppa:
            f.write(json.dumps(x, ensure_ascii=False) + "\n")
    print(f"[PPA] raw={len(ppa)}/{len(meta)} missing={len(missing)} "
          f"ai={sum(x['label']==1 for x in ppa)} human={sum(x['label']==0 for x in ppa)}")

    # ---------- 2. CodeNet: chi C/C++ ----------
    raw = read_parquet(args.parquet, args.limit, args.seed, None)
    reject = {}
    seen_hash, seen_skel = set(), {}
    kept, quarantined = [], []
    for date, text in raw:
        ok, why = is_c_cpp(text)
        if not ok:
            reject[why] = reject.get(why, 0) + 1
            continue
        code = norm_ws(text)
        h = hashlib.sha256(code.encode()).hexdigest()
        if h in seen_hash:
            reject["exact_dup"] = reject.get("exact_dup", 0) + 1
            continue
        sk = skeleton(code)
        if sk in seen_skel:
            reject["near_dup"] = reject.get("near_dup", 0) + 1
            continue
        seen_hash.add(h)
        seen_skel[sk] = True
        split = "test" if int(hashlib.sha1(sk.encode()).hexdigest()[:8], 16) % 100 < 20 else "train"
        rec = {
            "id": f"codenet-{len(kept)+len(quarantined)}",
            "language": "cpp", "label": 0, "group": f"sk-{sk[:16]}",
            "source": "CodeNet", "year": int(date), "code": code, "split": split,
            "hash": h, "skeleton": sk,
        }
        reasons = []
        if brace_balance(code) != 0:
            reasons.append("unbalanced_braces")
        if hardcoded(code):
            reasons.append("hardcoded_output_suspect")
        if len(code) < 120:
            rec["short"] = True
        if reasons:
            rec["reasons"] = reasons
            quarantined.append(rec)
        else:
            kept.append(rec)

    # uu tien nam gan day nhung van giu mau theo nam
    kept.sort(key=lambda r: (-r["year"], r["id"]))
    step = max(1, len(kept) // args.keep)
    sample = kept[::step][: args.keep]
    used_skel = {r["skeleton"] for r in sample}
    quarantined = [q for q in quarantined if q["skeleton"] not in used_skel][: args.keep]

    # code day du cho buoc trich feature
    with open(os.path.join(OUT, "codenet_cpp_raw.jsonl"), "w", encoding="utf-8") as f:
        for rec in sample:
            f.write(json.dumps(rec, ensure_ascii=False) + "\n")
        for rec in quarantined:
            rec2 = dict(rec)
            rec2["prefilter"] = True
            f.write(json.dumps(rec2, ensure_ascii=False) + "\n")

    for rec in sample + quarantined:
        rec.pop("code", None)
    with open(os.path.join(OUT, "codenet_cpp.jsonl"), "w", encoding="utf-8") as f:
        for rec in sample:
            f.write(json.dumps(rec, ensure_ascii=False) + "\n")
    with open(os.path.join(OUT, "codenet_cpp_quarantine.jsonl"), "w", encoding="utf-8") as f:
        for rec in quarantined:
            f.write(json.dumps(rec, ensure_ascii=False) + "\n")

    summary = {
        "parquet": args.parquet, "sampled_rows": len(raw), "keep": len(sample),
        "quarantined_prefilter": len(quarantined), "rejected": reject,
        "years": {str(y): sum(1 for r in sample if r["year"] == y) for y in sorted({r["year"] for r in sample})},
    }
    with open(os.path.join(OUT, "summary_prep.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)
    print("[CodeNet]", json.dumps(summary, ensure_ascii=False)[:800])


if __name__ == "__main__":
    main()
