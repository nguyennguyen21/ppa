# -*- coding: utf-8 -*-
"""
Them feature "van phong tac gia" (khong phu thuoc mien bai) vao bo snippet,
de xem 58 feature cu thua cai gi.

Y tuong: 58 feature hien co do do dai / mat do / thut le / dat ten. Chung khong
bat duoc: cach viet comment (Buoc 1, Goi y...), banner chia muc, dung std::,
range-for, auto, cout vs printf, khoang trang quanh dau =, tab vs 4 space.
Do la cac dau vet "nguoi/AI viet theo kieu nao", it phu thuoc bai toan.

Ghi snippet_plus/snippet/feat_snip_*.jsonl = feature cu + feature moi, giu nguyen
id/label/split/source/group de SnippetEval.java doc duoc (truyen dir=snippet_plus).
"""
import os
import re
import sys
import json
import statistics as st

sys.stdout.reconfigure(encoding="utf-8")

BASE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(BASE, "snippet")
DST = os.path.join(BASE, "snippet_plus", "snippet")

DIV = re.compile(r"(?m)^[ \t]*//[ \t]*[-=*_]{3,}")
STEP = re.compile(
    r"(?im)^[ \t]*(?://|/\*)[ \t]*(b\u01b0\u1edbc|buoc|g\u1ee3i \u00fd|goi y|kh\u1edfi t\u1ea1o|"
    r"khoi tao|duy\u1ec7t|duyet|tr\u1ea3 v\u1ec1|tra ve|nh\u1eadp|nhap|xu\u1ea5t|xuat|"
    r"s\u1eed d\u1ee5ng|su dung|t\u00ednh|tinh|ki\u1ec3m tra|kiem tra|khai b\u00e1o|khai bao)\b"
)
VN = re.compile(r"[ăâđêôơưàáảãạằắẳẵặầấẩẫậèéẻẽẹềếểễệìíỉĩịòóỏõọồốổỗộờớởỡợùúủũụừứửữựỳýỷỹỵ]", re.I)
COMMENT = re.compile(r"//[^\n]*")
RANGE_FOR = re.compile(r"for\s*\([^;{}]*:[^;{}]*\)")
ASSIGN = re.compile(r"[A-Za-z0-9_\]\)]\s?=\s?[^=]")


def feats(code):
    lines = code.splitlines()
    n = max(1, len(lines))
    comments = COMMENT.findall(code)
    ncom = max(1, len(comments))
    words = [len(c[2:].split()) for c in comments if c[2:].strip()]
    assign = ASSIGN.findall(code)
    spaced = len(re.findall(r"[A-Za-z0-9_\]\)] = [^=]", code))
    ind_tab = sum(1 for l in lines if l.startswith("\t"))
    ind4 = sum(1 for l in lines if re.match(r"^( {4})+", l))
    ind2 = sum(1 for l in lines if re.match(r"^( {2})+", l))
    indented = sum(1 for l in lines if l[:1] in (" ", "\t"))
    return {
        "x_divider": len(DIV.findall(code)) / n,
        "x_stepComment": len(STEP.findall(code)) / ncom,
        "x_vietComment": len([c for c in comments if VN.search(c)]) / ncom,
        "x_commentWords": st.median(words) if words else 0.0,
        "x_stdPrefix": len(re.findall(r"\bstd::", code)) / n,
        "x_bitsInclude": 1 if "bits/stdc++" in code else 0,
        "x_usingNs": 1 if re.search(r"using\s+namespace\s+std", code) else 0,
        "x_rangeFor": len(RANGE_FOR.findall(code)) / n,
        "x_autoKw": len(re.findall(r"\bauto\b", code)) / n,
        "x_endl": len(re.findall(r"\bendl\b", code)) / n,
        "x_cout": len(re.findall(r"\bcout\b", code)) / n,
        "x_printf": len(re.findall(r"\bprintf\s*\(", code)) / n,
        "x_spacedAssign": (spaced / len(assign)) if assign else 0.0,
        "x_tabIndent": ind_tab / max(1, indented),
        "x_indent4": ind4 / max(1, indented),
        "x_indent2": ind2 / max(1, indented),
        "x_trailingWs": sum(1 for l in lines if l != l.rstrip()) / n,
        "x_longestLine": max([len(l) for l in lines] + [0]),
    }


def main():
    os.makedirs(DST, exist_ok=True)
    names = ["lc", "sv", "ppa", "ai", "hf", "frag", "cn"]
    for name in names:
        code_path = os.path.join(SRC, f"snip_{name}.jsonl")
        feat_path = os.path.join(SRC, f"feat_snip_{name}.jsonl")
        if not (os.path.exists(code_path) and os.path.exists(feat_path)):
            print(f"skip {name}")
            continue
        codes, old = {}, {}
        for line in open(code_path, encoding="utf-8"):
            if line.strip():
                d = json.loads(line)
                codes[d["id"]] = d["code"]
        for line in open(feat_path, encoding="utf-8"):
            if line.strip():
                d = json.loads(line)
                old[d["id"]] = d
        out = []
        for cid, d in old.items():
            if cid not in codes:
                continue
            d["features"].update(feats(codes[cid]))
            out.append(d)
        path = os.path.join(DST, f"feat_snip_{name}.jsonl")
        with open(path, "w", encoding="utf-8") as f:
            for d in out:
                f.write(json.dumps(d, ensure_ascii=False) + "\n")
        print(f"{name:5s} n={len(out):5d} features={len(out[0]['features'])}")


if __name__ == "__main__":
    main()
