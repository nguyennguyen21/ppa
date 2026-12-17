"""Lay code C++ tu dataset leetcode-codegen-cpp (HF, 4025 dong).

- Code nam trong messages[role=assistant], boc trong ```cpp ... ```.
- Nguon: doocs/leetcode (nguoi viet) => nhan human (label 0).
- Loc: bo rong/qua ngan/qua dai, ngoac lech, khong co ham, trung lap (exact + skeleton).
- Chia train/test theo slug de cung problem khong nam ca 2 phia.
"""
import argparse
import collections
import hashlib
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "out")
DEFAULT_PARQUET = os.path.expanduser(
    r"~/OneDrive/Desktop/Data_code_url_internet/leetcode-codegen-cpp/data/train-00000-of-00001.parquet")


def strip_fence(text):
    m = re.search(r"```(?:cpp|c\+\+)?\s*\n(.*?)```", text, re.S)
    return m.group(1) if m else text


def norm_ws(code):
    code = code.replace("\r\n", "\n").replace("\r", "\n")
    return "\n".join(ln.rstrip() for ln in code.split("\n")).strip()


def skeleton(code):
    c = re.sub(r"//[^\n]*|/\*.*?\*/", "", code, flags=re.S)
    c = re.sub(r'"(?:\\.|[^"\\])*"', '"S"', c)
    c = re.sub(r"'(?:\\.|[^'\\])*'", "'C'", c)
    c = re.sub(r"\b\d+\b", "N", c)
    c = re.sub(r"\b[A-Za-z_]\w*\b", "I", c)
    return re.sub(r"\s+", "", c)


def brace_balance(code):
    depth = 0
    in_s = None
    i = 0
    while i < len(code):
        c = code[i]
        if in_s:
            if c == "\\":
                i += 2
                continue
            if c == in_s:
                in_s = None
        elif c in "\"'":
            in_s = c
        elif c == "/" and i + 1 < len(code) and code[i + 1] == "/":
            j = code.find("\n", i)
            i = len(code) if j < 0 else j
            continue
        elif c == "/" and i + 1 < len(code) and code[i + 1] == "*":
            j = code.find("*/", i + 2)
            i = len(code) if j < 0 else j + 2
            continue
        elif c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth < 0:
                return -1
        i += 1
    return depth


def has_function(code):
    return re.search(r"[A-Za-z_]\w*\s*\([^;{}]*\)\s*(?:const\s*)?\{", code) is not None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--parquet", default=DEFAULT_PARQUET)
    ap.add_argument("--keep", type=int, default=4000)
    args = ap.parse_args()

    import duckdb
    con = duckdb.connect()
    rows = con.sql(f"select slug, solution_id, primary_algorithm, messages from '{args.parquet}'").fetchall()

    keep, reject = [], collections.Counter()
    seen_hash, seen_skel = set(), set()
    for slug, sol_id, alg, messages in rows:
        asst = [m["content"] for m in messages if m["role"] == "assistant"]
        if not asst:
            reject["no_assistant"] += 1
            continue
        code = norm_ws(strip_fence(asst[-1]))
        if len(code) < 120:
            reject["too_short"] += 1
            continue
        if len(code) > 8000:
            reject["too_long"] += 1
            continue
        if brace_balance(code) != 0:
            reject["unbalanced_braces"] += 1
            continue
        if not has_function(code):
            reject["no_function"] += 1
            continue
        h = hashlib.sha256(code.encode()).hexdigest()
        if h in seen_hash:
            reject["exact_dup"] += 1
            continue
        sk = skeleton(code)
        if sk in seen_skel:
            reject["near_dup"] += 1
            continue
        seen_hash.add(h)
        seen_skel.add(sk)
        split = "test" if int(hashlib.sha1(slug.encode()).hexdigest()[:8], 16) % 100 < 20 else "train"
        keep.append({
            "id": f"leetcode-{len(keep)}",
            "language": "cpp", "label": 0, "source": "LeetCode",
            "group": "lc-" + hashlib.sha1(slug.encode()).hexdigest()[:12],
            "slug": slug, "solution_id": sol_id, "algorithm": alg,
            "split": split, "code": code,
            "hash": h, "skeleton": sk,
        })
        if len(keep) >= args.keep:
            break

    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, "leetcode_raw.jsonl"), "w", encoding="utf-8") as f:
        for r in keep:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")

    lines = [r["code"].count("\n") + 1 for r in keep]
    has_include = sum("#include" in r["code"] for r in keep)
    has_main = sum(re.search(r"\bmain\s*\(", r["code"]) is not None for r in keep)
    has_class = sum("class Solution" in r["code"] for r in keep)
    has_comment = sum(("//" in r["code"]) or ("/*" in r["code"]) for r in keep)
    summary = {
        "parquet": args.parquet,
        "rows_in_parquet": len(rows),
        "kept": len(keep),
        "rejected": dict(reject),
        "train": sum(r["split"] == "train" for r in keep),
        "test": sum(r["split"] == "test" for r in keep),
        "with_include": has_include,
        "with_main": has_main,
        "with_class_solution": has_class,
        "with_comment": has_comment,
        "lines_median": sorted(lines)[len(lines) // 2],
        "lines_p90": sorted(lines)[int(len(lines) * 0.9)],
        "algorithms": dict(collections.Counter(r["algorithm"] for r in keep).most_common(10)),
    }
    with open(os.path.join(OUT, "summary_leetcode.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
