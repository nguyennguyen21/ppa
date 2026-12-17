# -*- coding: utf-8 -*-
"""
Kiem ke + kiem tra chat luong cac bo du lieu moi trong
  C:\\Users\\khain\\OneDrive\\Desktop\\Data_code_url_internet

Gom:
  chatGPT-create-code, claude-create-code, deepseek-create-code,
  gemini-create-code, qwen-create-code   -> AI viet tren giao trinh 6 chuong
  ChatGenaration-SV-and-AI/Code          -> AI_xx (AI) + SV_xx (sinh vien)

Viec lam:
  1. Doc metadata tung file (nguon, chuong, bai, ngon ngu).
  2. Kiem tra chat luong: stub (YOUR CODE HERE/TODO), ham rong, mat main,
     ngoac le, file rong.
  3. Khop bai giua cac model (cung bai -> cung nhom de chia khong ro ri).
  4. Do trung lap: exact digest, C vs CPP, giua cac model, va ro ri voi
     du lieu PPA / LeetCode da co.
  5. Ghi course/inventory.csv, course/summary.json, course/course_raw.jsonl
     (schema giong clean/raw_clean.jsonl de FeatureDump doc duoc).

Khong dung argparse cho gon: chay `python ingest_course_corpus.py`.
"""
import os
import re
import sys
import json
import csv
import hashlib
import collections
import itertools

sys.stdout.reconfigure(encoding="utf-8")

DATA_ROOT = r"C:\Users\khain\OneDrive\Desktop\Data_code_url_internet"
BASE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(BASE, "course")
PPA_CLEAN = os.path.join(BASE, "clean", "raw_clean.jsonl")
LEETCODE_RAW = os.path.join(BASE, "out", "leetcode_raw.jsonl")
CODEnet_RAW = os.path.join(BASE, "out", "codenet_cpp_raw.jsonl")

GEN_DIRS = {
    "chatgpt": "chatGPT-create-code",
    "claude": "claude-create-code",
    "deepseek": "deepseek-create-code",
    "gemini": "gemini-create-code",
    "qwen": "qwen-create-code",
}
SV_DIR = os.path.join("ChatGenaration-SV-and-AI", "Code")

STUB_RE = re.compile(r"YOUR\s+CODE\s+HERE|\bTODO\b|\bFIXME\b|chua\s+cai\s+dat|chưa\s+cài\s+đặt|implement\s+here", re.I)


# ---------------------------------------------------------------- helpers
def skeleton(code):
    c = re.sub(r"//[^\n]*|/\*.*?\*/", "", code, flags=re.S)
    c = re.sub(r'"(?:\\.|[^"\\])*"', '"S"', c)
    c = re.sub(r"'(?:\\.|[^'\\])*'", "'C'", c)
    c = re.sub(r"\b\d+\b", "N", c)
    c = re.sub(r"\b[A-Za-z_]\w*\b", "I", c)
    return re.sub(r"\s+", "", c)


def tokens(code):
    return re.findall(r"[A-Za-z_]\w*|\d+|[^\sA-Za-z_0-9]", code)


def sha(s):
    return hashlib.sha1(s.encode("utf-8", "replace")).hexdigest()


def jaccard(a, b):
    if not a or not b:
        return 0.0
    return len(a & b) / len(a | b)


def shingles(code, k=5):
    """Tap k-gram token cua code goc (khong skeleton) de do gan trung."""
    t = tokens(code)
    if len(t) < k:
        return {tuple(t)} if t else set()
    return {tuple(t[i:i + k]) for i in range(len(t) - k + 1)}


def strip_code_only(code):
    """Bo comment + string + khoang trang, de kiem tra ham rong."""
    c = re.sub(r"//[^\n]*", "", code)
    c = re.sub(r"/\*.*?\*/", "", c, flags=re.S)
    c = re.sub(r'"(?:\\.|[^"\\])*"', '""', c)
    c = re.sub(r"'(?:\\.|[^'\\])*'", "''", c)
    return c


def empty_bodies(code):
    """Dem than ham chi co comment/rong: {...} khong con lenh nao."""
    c = strip_code_only(code)
    n = 0
    for m in re.finditer(r"\{([^{}]*)\}", c):
        body = m.group(1).strip()
        # bo khai bao kieu `return x;` rong van la lenh -> giu
        if body == "" or body == ";":
            n += 1
    return n


def brace_balance(code):
    c = strip_code_only(code)
    return c.count("{") - c.count("}")


def strip_bom(code):
    return code.lstrip("\ufeff")


# ---------------------------------------------------------------- parse path
def parse_problem(gen, rel):
    """Tra ve (chapter, problem_index, language) tu duong dan tuong doi."""
    parts = rel.replace("/", os.sep).split(os.sep)
    name = parts[-1]
    ext = os.path.splitext(name)[1].lower()
    lang = "c" if ext == ".c" else "cpp"
    ch = None
    idx = None
    for p in parts[:-1]:
        m = re.match(r"(?i)^chuong[_\s-]*0*(\d+)", p) or re.match(r"(?i)^chapter\s*0*(\d+)", p)
        if m:
            ch = int(m.group(1))
            break
    base = os.path.splitext(name)[0]
    if gen == "chatgpt":
        m = re.match(r"(?i)^Bai[_\s-]*(\d+)$", base)
        idx = int(m.group(1)) if m else None
    elif gen == "claude":
        m = re.match(r"(?i)^cau[_\s-]*(\d+)", base)
        idx = int(m.group(1)) if m else None
    elif gen == "deepseek":
        m = re.match(r"(?i)^Bai[_\s-]*(\d+)", base)
        idx = int(m.group(1)) if m else None
    elif gen == "gemini":
        m = re.match(r"(?i)^c(\d+)_bai[_\s-]*(\d+)", base)
        if m:
            ch = ch or int(m.group(1))
            idx = int(m.group(2))
        else:
            m = re.match(r"(?i)^c(\d+)_?(\d+)", base)
            if m:
                ch = ch or int(m.group(1))
                idx = int(m.group(2))
    elif gen == "qwen":
        m = re.match(r"(?i)^cau[_\s-]*(\d+)", base)
        idx = int(m.group(1)) if m else None
    if idx is None:
        m = re.search(r"(?i)(?:bai|cau)[_\s-]*(\d+)", base)
        idx = int(m.group(1)) if m else None
    return ch, idx, lang


def parse_sv(rel):
    name = os.path.splitext(os.path.basename(rel))[0]
    m = re.match(r"^(AI|SV)_(\d+)_", name)
    if m:
        return m.group(1).lower(), int(m.group(2))
    return None, None


# ---------------------------------------------------------------- load refs
def load_codes(path):
    """Doc code tham chieu -> list (id, source, label, split, shingle-set)."""
    out = []
    if not os.path.exists(path):
        print(f"  [warn] thieu {path}")
        return out
    with open(path, encoding="utf-8") as f:
        for line in f:
            if not line.strip():
                continue
            d = json.loads(line)
            code = d.get("code") or ""
            if code:
                out.append((d.get("id", "?"), d.get("source", "?"), d.get("label"),
                            d.get("split", "?"), shingles(code)))
    return out


def build_index(refs):
    idx = collections.defaultdict(list)
    for i, (_, _, _, _, sh) in enumerate(refs):
        for s in sh:
            idx[s].append(i)
    return idx


def best_match(sh, refs, idx):
    """Jaccard lon nhat, dem bang index thay vi so sanh ca cap."""
    shared = collections.Counter()
    for s in sh:
        for i in idx.get(s, ()):
            shared[i] += 1
    best, bi = 0.0, None
    for i, c in shared.items():
        j = c / (len(sh) + len(refs[i][4]) - c)
        if j > best:
            best, bi = j, i
    return best, (refs[bi] if bi is not None else None)


# ---------------------------------------------------------------- main
def main():
    os.makedirs(OUT, exist_ok=True)
    rows = []
    codes = {}

    def add(gen, rel, path):
        raw = open(path, "rb").read()
        code = strip_bom(raw.decode("utf-8", "replace"))
        if not code.strip():
            return
        if gen == "sv":
            kind, pidx = parse_sv(rel)
            if kind not in ("ai", "sv"):
                return
            label = 1 if kind == "ai" else 0
            ch, idx, lang = None, pidx, "cpp"
            source = "COURSE_AI:chatgpt-sv-set" if kind == "ai" else "COURSE_SV:synthetic"
            group = f"course-sv-p{pidx:02d}"
            generator = "unknown-sv-set" if kind == "ai" else "student"
        else:
            ch, idx, lang = parse_problem(gen, rel)
            label = 1
            source = f"COURSE_AI:{gen}"
            generator = gen
            if ch is None or idx is None:
                group = "course-unk-" + sha(rel)[:8]
            else:
                group = f"course-ch{ch}-p{idx:02d}"
        # was main / stub checks
        sk = skeleton(code)
        row = {
            "id": f"course-{gen}-{sha(rel)[:10]}",
            "source": source,
            "generator": generator,
            "chapter": ch,
            "problem": idx,
            "language": lang,
            "label": label,
            "group": group,
            "path": os.path.relpath(path, DATA_ROOT),
            "sha1": sha(code),
            "skeleton": sha(sk),
            "bytes": len(raw),
            "lines": code.count("\n") + 1,
            "hasMain": bool(re.search(r"\bmain\s*\(", code)),
            "wrapUnitTest": "#ifndef UNIT_TEST" in code,
            "hasInclude": "#include" in code,
            "braceBal": brace_balance(code),
            "stubMarker": bool(STUB_RE.search(code)),
            "emptyBodies": empty_bodies(code),
            "commentLines": len(re.findall(r"(?m)^\s*(?://|/\*|\*)", code)),
        }
        row["kind"] = ("template" if row["stubMarker"] else
                       "complete" if row["hasMain"] else
                       "fragment" if not row["hasInclude"] else "partial")
        row["badStub"] = row["kind"] in ("template", "partial") or abs(row["braceBal"]) > 0
        rows.append(row)
        codes[row["id"]] = (code, sk)

    for gen, d in GEN_DIRS.items():
        p = os.path.join(DATA_ROOT, d)
        for dp, _, fs in os.walk(p):
            for f in sorted(fs):
                if f.lower().endswith((".c", ".cpp")):
                    path = os.path.join(dp, f)
                    add(gen, os.path.relpath(path, p), path)
    p = os.path.join(DATA_ROOT, SV_DIR)
    for f in sorted(os.listdir(p)):
        if f.lower().endswith((".c", ".cpp", ".cc")):
            path = os.path.join(p, f)
            add("sv", f, path)

    print(f"doc duoc {len(rows)} file")

    # ---------------- trung lap
    by_sha = collections.Counter(r["sha1"] for r in rows)
    by_sk = collections.Counter(r["skeleton"] for r in rows)
    exact_dup_files = sum(c - 1 for c in by_sha.values() if c > 1)
    sk_dup_files = sum(c - 1 for c in by_sk.values() if c > 1)

    # C vs CPP cung bai
    pair = collections.defaultdict(dict)
    for r in rows:
        if r["chapter"] is not None:
            pair[(r["generator"], r["chapter"], r["problem"])][r["language"]] = r
    c_cpp_same = c_cpp_pairs = 0
    for key, d in pair.items():
        if "c" in d and "cpp" in d:
            c_cpp_pairs += 1
            if d["c"]["sha1"] == d["cpp"]["sha1"]:
                c_cpp_same += 1

    # bai nao co mat o bao nhieu model
    prob_models = collections.defaultdict(set)
    for r in rows:
        if r["chapter"] is not None and r["language"] == "cpp":
            prob_models[(r["chapter"], r["problem"])].add(r["generator"])
    cover = collections.Counter(len(v) for v in prob_models.values())

    # ---------------- ro ri voi du lieu cu
    print("doc du lieu tham chieu (PPA / LeetCode / CodeNet) ...")
    refs = {
        "PPA": load_codes(PPA_CLEAN),
        "LeetCode": load_codes(LEETCODE_RAW),
        "CodeNet": load_codes(CODEnet_RAW),
    }
    for k, v in refs.items():
        print(f"  {k}={len(v)}")
    idxs = {k: build_index(v) for k, v in refs.items()}

    leaks = []
    for r in rows:
        code, sk = codes[r["id"]]
        sh = shingles(code)
        for name, refs_ in refs.items():
            best, who = best_match(sh, refs_, idxs[name])
            r["max" + name] = round(best, 4)
            if best >= 0.60:
                leaks.append({"id": r["id"], "source": r["source"], "kind": r["kind"],
                              "ref": name, "similarity": round(best, 4),
                              "refId": who[0], "refLabel": who[2], "refSplit": who[3]})

    # ---------------- chia nhom -> split
    def split_of(group):
        h = int(sha(group)[:8], 16) % 100
        return "train" if h < 70 else ("val" if h < 85 else "test")

    for r in rows:
        r["split"] = split_of(r["group"])

    # ---------------- ghi
    inv = os.path.join(OUT, "inventory.csv")
    cols = ["id", "source", "generator", "chapter", "problem", "language", "label",
            "kind", "group", "split", "path", "sha1", "skeleton", "bytes", "lines", "hasMain",
            "hasInclude", "wrapUnitTest", "braceBal", "stubMarker", "emptyBodies",
            "commentLines", "badStub", "maxPPA", "maxLeetCode", "maxCodeNet"]
    with open(inv, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=cols, extrasaction="ignore")
        w.writeheader()
        for r in sorted(rows, key=lambda x: (x["source"], x["chapter"] or 0,
                                             x["problem"] or 0, x["language"])):
            w.writerow(r)

    # jsonl cho FeatureDump
    raw_path = os.path.join(OUT, "course_raw.jsonl")
    with open(raw_path, "w", encoding="utf-8") as f:
        for r in sorted(rows, key=lambda x: x["id"]):
            code, sk = codes[r["id"]]
            rec = {
                "id": r["id"], "language": r["language"], "label": str(r["label"]),
                "group": r["group"], "source": r["source"], "split": r["split"],
                "generator": r["generator"], "chapter": r["chapter"], "problem": r["problem"],
                "hash": r["sha1"], "skeleton": r["skeleton"], "kind": r["kind"],
                "badStub": r["badStub"], "maxPPA": r["maxPPA"],
                "maxLeetCode": r["maxLeetCode"], "maxCodeNet": r["maxCodeNet"],
                "code": code,
            }
            f.write(json.dumps(rec, ensure_ascii=False) + "\n")

    # ---------------- summary
    def stat(sel):
        sub = [r for r in rows if sel(r)]
        return {
            "files": len(sub),
            "exactUnique": len({r["sha1"] for r in sub}),
            "skeletonUnique": len({r["skeleton"] for r in sub}),
            "kinds": dict(collections.Counter(r["kind"] for r in sub)),
            "badStub": sum(1 for r in sub if r["badStub"]),
            "stubMarker": sum(1 for r in sub if r["stubMarker"]),
            "noMain": sum(1 for r in sub if not r["hasMain"]),
            "braceBad": sum(1 for r in sub if abs(r["braceBal"]) > 0),
            "medianLines": sorted(r["lines"] for r in sub)[len(sub) // 2] if sub else 0,
            "leakPPA60": sum(1 for r in sub if r["maxPPA"] >= 0.60),
            "leakLC60": sum(1 for r in sub if r["maxLeetCode"] >= 0.60),
            "splits": dict(collections.Counter(r["split"] for r in sub)),
        }

    summary = {
        "total": len(rows),
        "bySource": {k: stat(lambda r, k=k: r["source"] == k)
                     for k in sorted({r["source"] for r in rows})},
        "byLanguage": {k: stat(lambda r, k=k: r["language"] == k)
                       for k in sorted({r["language"] for r in rows})},
        "duplicates": {
            "exactDuplicateFiles": exact_dup_files,
            "skeletonDuplicateFiles": sk_dup_files,
            "cCppPairs": c_cpp_pairs,
            "cCppByteIdentical": c_cpp_same,
        },
        "problemCoverage": {
            "cppProblems": len(prob_models),
            "modelsPerProblem": {str(k): v for k, v in sorted(cover.items())},
            "problemsAllFive": sum(1 for v in prob_models.values() if len(v) == 5),
        },
        "leakage": {
            "count60": dict(collections.Counter(x["ref"] for x in leaks)),
            "bySource60": dict(collections.Counter(f'{x["ref"]}|{x["source"]}' for x in leaks)),
            "maxPPA": max((r["maxPPA"] for r in rows), default=0),
            "maxLeetCode": max((r["maxLeetCode"] for r in rows), default=0),
            "maxCodeNet": max((r["maxCodeNet"] for r in rows), default=0),
        },
        "leakExamples": sorted(leaks, key=lambda x: -x["similarity"])[:25],
    }
    with open(os.path.join(OUT, "summary.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)

    print(json.dumps({k: summary[k] for k in ("total", "duplicates", "problemCoverage", "leakage")},
                     ensure_ascii=False, indent=2))
    print("\nTheo nguon:")
    for k, v in summary["bySource"].items():
        print(f"  {k:32s} n={v['files']:5d} uniq={v['skeletonUnique']:5d} badStub={v['badStub']:4d} "
              f"noMain={v['noMain']:4d} lines~{v['medianLines']:4d} {v['splits']}")
    print(f"\nGhi {inv}\n    {raw_path}")


if __name__ == "__main__":
    main()
