# -*- coding: utf-8 -*-
"""
Tao bo "snippet" (chi ham, khong main, khong include) de do xem co tach duoc
AI viet doan ngan khoi nguoi viet doan ngan khong.

- Human: LeetCode bo vo `class Solution { ... };` -> cac ham roi.
- AI: file day du cua chatgpt/claude/gemini/qwen -> bo main/include, giu ham.
- Test that: 200 manh Gemini (frag) viet truc tiep duoi dang ham, chua tung hoc.

Ghi snippet/snip_*.jsonl (co code + split + group + label) de FeatureDump chay.
"""
import os
import re
import sys
import json
import hashlib
import collections

sys.stdout.reconfigure(encoding="utf-8")

BASE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(BASE, "snippet")
CLEAN = os.path.join(BASE, "clean")
COURSE = os.path.join(BASE, "course")
RAW = os.path.join(BASE, "out")


def sha(s):
    return hashlib.sha1(s.encode("utf-8", "replace")).hexdigest()


def skeleton(code):
    c = re.sub(r"//[^\n]*|/\*.*?\*/", "", code, flags=re.S)
    c = re.sub(r'"(?:\\.|[^"\\])*"', '"S"', c)
    c = re.sub(r"'(?:\\.|[^'\\])*'", "'C'", c)
    c = re.sub(r"\b\d+\b", "N", c)
    c = re.sub(r"\b[A-Za-z_]\w*\b", "I", c)
    return re.sub(r"\s+", "", c)


FUNC_RE = re.compile(
    r"(?m)^[ \t]*(?:template\s*<[^>]*>\s*)?"
    r"(?:static\s+|inline\s+|constexpr\s+|virtual\s+|unsigned\s+|const\s+|struct\s+)*"
    r"[A-Za-z_][\w:<>,\[\]\*& ]*\s+[A-Za-z_]\w*\s*\([^;{}]*\)\s*(?:const\s*)?\{"
)


def close_brace(code, start):
    """start = chi so '{' ; tra ve chi so sau '}' khop, hoac -1."""
    depth = 0
    i = start
    in_str = in_chr = False
    in_line = in_block = False
    while i < len(code):
        c = code[i]
        nxt = code[i + 1] if i + 1 < len(code) else ""
        if in_line:
            if c == "\n":
                in_line = False
        elif in_block:
            if c == "*" and nxt == "/":
                in_block = False
                i += 1
        elif in_str:
            if c == "\\":
                i += 1
            elif c == '"':
                in_str = False
        elif in_chr:
            if c == "\\":
                i += 1
            elif c == "'":
                in_chr = False
        else:
            if c == "/" and nxt == "/":
                in_line = True
                i += 1
            elif c == "/" and nxt == "*":
                in_block = True
                i += 1
            elif c == '"':
                in_str = True
            elif c == "'":
                in_chr = True
            elif c == "{":
                depth += 1
            elif c == "}":
                depth -= 1
                if depth == 0:
                    return i + 1
        i += 1
    return -1


def extract_functions(code, drop_main=True):
    """Tra ve text cac ham dinh nghia o bat ky muc nao (bo main neu can)."""
    out = []
    for m in FUNC_RE.finditer(code):
        header = m.group(0)
        name_m = re.search(r"([A-Za-z_]\w*)\s*\([^;{}]*\)\s*(?:const\s*)?\{$", header)
        if not name_m:
            continue
        name = name_m.group(1)
        if drop_main and name == "main":
            continue
        start = m.end() - 1
        end = close_brace(code, start)
        if end < 0:
            continue
        body = code[start:end]
        if len(body) < 20:
            continue
        out.append(code[m.start():end].strip())
    return out


def strip_class(code):
    """Bo vo class Solution {...}; giu ruot (da dedent)."""
    m = re.search(r"class\s+Solution\s*(?::[^{]*)?\{", code)
    if not m:
        return code
    start = m.end() - 1
    end = close_brace(code, start)
    if end < 0:
        return code
    inner = code[start + 1:end - 1]
    lines = []
    for ln in inner.splitlines():
        s = ln.strip()
        if s in ("public:", "private:", "protected:") or s == "":
            continue
        lines.append(ln[4:] if ln.startswith("    ") else ln)
    return "\n".join(lines)


def clean_snippet(funcs, keep_comments=False):
    txt = "\n\n".join(funcs).strip()
    if not txt:
        return ""
    txt = re.sub(r"^[ \t]*#include.*$", "", txt, flags=re.M)
    txt = re.sub(r"^[ \t]*using\s+namespace.*$", "", txt, flags=re.M)
    txt = re.sub(r"\n{3,}", "\n\n", txt).strip()
    if not keep_comments:
        # giu comment: comment la tin hieu phong cach, khong nen xoa khi danh gia
        pass
    return txt


def load(path, split_field="split"):
    with open(path, encoding="utf-8") as f:
        for line in f:
            if line.strip():
                yield json.loads(line)


def emit(name, rows, note):
    seen_skeletons = {}
    out = []
    for r in rows:
        code = r["code"].strip()
        if not code or len(code) < 20:
            continue
        sk = sha(skeleton(code))
        if sk in seen_skeletons:
            continue
        seen_skeletons[sk] = 1
        out.append(r)
    path = os.path.join(OUT, name)
    with open(path, "w", encoding="utf-8") as f:
        for r in out:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")
    print(f"{name:26s} n={len(out):5d}   {note}")
    return out


def main():
    os.makedirs(OUT, exist_ok=True)

    # ---- human: LeetCode bo vo class
    lc = []
    for d in load(os.path.join(RAW, "leetcode_raw.jsonl")):
        code = d["code"]
        if re.search(r"class\s+Solution", code):
            inner = strip_class(code)
            funcs = extract_functions(inner, drop_main=False)
        else:
            funcs = extract_functions(code, drop_main=True)
        sn = clean_snippet(funcs)
        if sn:
            lc.append({"id": "snip-lc-" + d["id"].split("-")[-1], "language": "cpp",
                       "label": "0", "source": "SNIP_LC", "group": d["group"],
                       "split": d.get("split", "train"), "code": sn})
    emit("snip_lc.jsonl", lc, "human LeetCode (bo class Solution)")

    # ---- human: SV (course SV) bo main
    sv = []
    for d in load(os.path.join(COURSE, "course_full_cpp.jsonl")):
        if str(d["label"]) != "0":
            continue
        funcs = extract_functions(d["code"], drop_main=True)
        sn = clean_snippet(funcs)
        if sn:
            sv.append({"id": "snip-" + d["id"], "language": "cpp", "label": "0",
                       "source": "SNIP_SV", "group": d["group"], "split": d["split"], "code": sn})
    emit("snip_sv.jsonl", sv, "human SV (bo main)")

    # ---- human: PPA (bo main)
    ppa = []
    for d in load(os.path.join(CLEAN, "raw_clean.jsonl")):
        if str(d["label"]) != "0":
            continue
        funcs = extract_functions(d["code"], drop_main=True)
        sn = clean_snippet(funcs)
        if sn:
            ppa.append({"id": "snip-" + d["id"], "language": "cpp", "label": "0",
                        "source": "SNIP_PPA", "group": d["group"], "split": d["split"], "code": sn})
    emit("snip_ppa.jsonl", ppa, "human PPA (bo main)")

    # ---- AI: course complete (chatgpt/claude/gemini/qwen) bo main
    ai = []
    for d in load(os.path.join(COURSE, "course_full_cpp.jsonl")):
        if str(d["label"]) != "1" or not d["source"].startswith("COURSE_AI:"):
            continue
        gen = d["source"].split(":")[1]
        if gen == "chatgpt-sv-set":
            continue  # bo bai rieng, khac bo giao trinh
        funcs = extract_functions(d["code"], drop_main=True)
        sn = clean_snippet(funcs)
        if sn:
            ai.append({"id": "snip-" + d["id"], "language": "cpp", "label": "1",
                       "source": "SNIP_AI:" + gen, "group": d["group"], "split": d["split"], "code": sn})
    emit("snip_ai.jsonl", ai, "AI course (bo main)")

    # ---- AI that: HF ChatGPT-4/3.5, bo main neu co
    hf = []
    for d in load(os.path.join(CLEAN, "hf_raw.jsonl")):
        if str(d["label"]) != "1":
            continue
        funcs = extract_functions(d["code"], drop_main=True)
        sn = clean_snippet(funcs if funcs else [d["code"]])
        if sn:
            hf.append({"id": "snip-" + d["id"], "language": "cpp", "label": "1",
                       "source": "SNIP_HF", "group": d["group"], "split": d["split"], "code": sn})
    emit("snip_hf.jsonl", hf, "AI that ChatGPT (bo main)")

    # ---- test that: manh Gemini viet truc tiep
    fr = []
    for d in load(os.path.join(COURSE, "course_frag_cpp.jsonl")):
        fr.append({"id": "snip-" + d["id"], "language": "cpp", "label": "1",
                   "source": "SNIP_FRAG:gemini", "group": d["group"],
                   "split": d["split"], "code": d["code"]})
    emit("snip_frag.jsonl", fr, "manh Gemini that (giu nguyen)")

    # ---- thong ke
    stat = collections.Counter()
    for name in ["snip_lc", "snip_sv", "snip_ppa", "snip_ai", "snip_hf", "snip_frag"]:
        p = os.path.join(OUT, name + ".jsonl")
        n = sum(1 for _ in open(p, encoding="utf-8"))
        stat[name] = n
    with open(os.path.join(OUT, "summary.json"), "w", encoding="utf-8") as f:
        json.dump(dict(stat), f, indent=2)
    print("\n", dict(stat))


if __name__ == "__main__":
    main()
