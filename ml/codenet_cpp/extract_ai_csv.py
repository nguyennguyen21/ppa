"""Lay ma C/C++ AI that (ChatGPT-4 / ChatGPT-3.5) tu HumanVsAI_CodeDataset.csv.

Nguon: Downloads/NCKH/.../DuLieu/HumanVsAI_CodeDataset.csv
  cot: problem_id, Sample_Code, Generated (Human/AI), Language, Source
  - AI: ChatGPT-4 1.551 + ChatGPT-3.5 638 (ca C va C++)
  - Human: CodeNet 2.188 (ca C va C++)
  - problem_id cua AI va Human KHONG trung nhau => khong ro ri giua 2 lop.

Day la nguon mau AI THAT, khac voi file "ai" trong PPA (von la ban viet lai
cua chinh file human cung sinh vien, do giong nhau 0,92-1,00).

Chia train/val/test theo problem_id, giu cung bai o mot phia.
Chay: python extract_ai_csv.py [--include-c]
"""
import argparse
import collections
import csv
import hashlib
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "clean")
DEFAULT_CSV = os.path.expanduser(
    r"~/Downloads/NCKH/NCKH/NV_Tuan1_ThuThapDuLieuVaTienXuLy/DuLieu/HumanVsAI_CodeDataset.csv")

TEST_RATIO = 0.10
VAL_RATIO = 0.10


def strip_fence(text):
    m = re.search(r"```(?:cpp|c\+\+|c)?\s*\n(.*?)```", text, re.S)
    return m.group(1) if m else text


def norm_ws(code):
    code = code.replace("\r\n", "\n").replace("\r", "\n").replace("\t", "    ")
    return "\n".join(ln.rstrip() for ln in code.split("\n")).strip()


def skeleton(code):
    c = re.sub(r"//[^\n]*|/\*.*?\*/", "", code, flags=re.S)
    c = re.sub(r'"(?:\\.|[^"\\])*"', '"S"', c)
    c = re.sub(r"'(?:\\.|[^'\\])*'", "'C'", c)
    c = re.sub(r"\b\d+\b", "N", c)
    c = re.sub(r"\b[A-Za-z_]\w*\b", "I", c)
    return re.sub(r"\s+", "", c)


def brace_balance(code):
    depth, quote, i = 0, None, 0
    while i < len(code):
        c = code[i]
        if quote:
            if c == "\\":
                i += 2
                continue
            if c == quote:
                quote = None
        elif c in "\"'":
            quote = c
        elif c.startswith("//", i):
            j = code.find("\n", i)
            i = len(code) if j < 0 else j
            continue
        elif c.startswith("/*", i):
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
    ap.add_argument("--csv", default=DEFAULT_CSV)
    ap.add_argument("--include-c", action="store_true")
    args = ap.parse_args()

    langs = {"C++"} | ({"C"} if args.include_c else set())
    keep, reject = [], collections.Counter()
    seen_hash = {}
    seen_skel = collections.defaultdict(set)

    with open(args.csv, encoding="utf-8", errors="replace", newline="") as f:
        for row in csv.DictReader(f):
            if row["Language"] not in langs:
                reject["language"] += 1
                continue
            label = 1 if row["Generated"] == "AI" else 0
            code = norm_ws(strip_fence(row["Sample_Code"] or ""))
            if len(code) < 120:
                reject["too_short"] += 1
                continue
            if len(code) > 20000:
                reject["too_long"] += 1
                continue
            if brace_balance(code) != 0:
                reject["unbalanced_braces"] += 1
                continue
            if not has_function(code):
                reject["no_function"] += 1
                continue
            if "```" in code:
                reject["markdown"] += 1
                continue
            h = hashlib.sha256(re.sub(r"\s+", " ", code).encode()).hexdigest()
            if h in seen_hash:
                if seen_hash[h] != label:
                    reject["label_conflict_dup"] += 1
                else:
                    reject["exact_dup"] += 1
                continue
            sk = skeleton(code)
            if sk in seen_skel[label]:
                reject["near_dup_same_label"] += 1
                continue
            seen_hash[h] = label
            seen_skel[label].add(sk)
            keep.append(dict(label=label, code=code, hash=h, skeleton=sk,
                             problem=row["problem_id"] or "unknown",
                             source=row["Source"] or "?", language=row["Language"]))

    # ---- chia theo problem_id, giu ty le AI/human ----
    by_label_problem = collections.defaultdict(lambda: collections.defaultdict(list))
    for r in keep:
        by_label_problem[r["label"]][r["problem"]].append(r)
    for label, groups in by_label_problem.items():
        gids = sorted(groups)
        n = sum(len(groups[g]) for g in gids)
        targets = {"test": round(n * TEST_RATIO), "val": round(n * VAL_RATIO)}
        targets["train"] = n - targets["test"] - targets["val"]
        got = {"train": 0, "val": 0, "test": 0}
        # problem lon nhat vao train truoc de test khong bi mot bai chiem het
        for g in sorted(gids, key=lambda g: -len(groups[g])):
            size = len(groups[g])
            cand = [s for s in ("test", "val") if got[s] + size <= targets[s]]
            split = max(cand, key=lambda s: targets[s] - got[s]) if cand else "train"
            got[split] += size
            for r in groups[g]:
                r["split"] = split

    keep.sort(key=lambda r: (r["label"], r["source"], r["problem"]))
    ai_n = sum(1 for r in keep if r["label"] == 1)
    counters = {"ai": 0, "human": 0}
    for r in keep:
        key = "ai" if r["label"] == 1 else "human"
        counters[key] += 1
        r["id"] = f"hf-{key}-{counters[key]:04d}"
        r["group"] = "prob-" + hashlib.sha1(r["problem"].encode()).hexdigest()[:12]

    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, "hf_raw.jsonl"), "w", encoding="utf-8") as f:
        for r in keep:
            f.write(json.dumps({
                "id": r["id"], "language": "cpp", "label": r["label"],
                "group": r["group"], "source": r["source"],
                "split": r["split"], "problem": r["problem"], "code": r["code"],
            }, ensure_ascii=False) + "\n")

    splits = {s: {"ai": 0, "human": 0} for s in ("train", "val", "test")}
    for r in keep:
        splits[r["split"]]["ai" if r["label"] == 1 else "human"] += 1
    summary = {
        "csv": args.csv, "language": sorted(langs),
        "kept": len(keep), "ai": ai_n, "human": len(keep) - ai_n,
        "rejected": dict(reject),
        "splits": splits,
        "sources": dict(collections.Counter(r["source"] for r in keep)),
        "problems": {"ai": len({r["problem"] for r in keep if r["label"] == 1}),
                     "human": len({r["problem"] for r in keep if r["label"] == 0})},
        "lines_median_ai": sorted(r["code"].count("\n") + 1 for r in keep if r["label"] == 1)[ai_n // 2],
        "lines_median_human": sorted(r["code"].count("\n") + 1 for r in keep if r["label"] == 0)[(len(keep) - ai_n) // 2],
    }
    with open(os.path.join(OUT, "summary_hf.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
