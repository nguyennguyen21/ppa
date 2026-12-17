# -*- coding: utf-8 -*-
"""
Chon mau tu course/inventory.csv de dua vao train.

Quy tac:
  - Bo toan bo deepseek: 460/460 file la khung bai tap ("YOUR CODE HERE"),
    khong co loi giai -> khong phai mau AI viet code.
  - Chi lay file "complete" (co main) cho bo chinh; gemini fragment/partial
    de rieng lam thi nghiem.
  - Chi C++ (giong CodeNet/PPA da dung); ban C de rieng.
  - Gop trung theo sha1 tren toan bo cac model.
  - Giu nguyen group = course-chN-pNN de chia khong ro ri bai.

Ghi:
  course/course_full_cpp.jsonl   AI complete + SV human, C++
  course/course_frag_cpp.jsonl   gemini fragment/partial, C++
  course/course_all_c.jsonl      ban C (chi de doi chieu)
  course/selection.json
"""
import os
import sys
import json
import collections
import pandas as pd

sys.stdout.reconfigure(encoding="utf-8")

BASE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(BASE, "course")
INV = os.path.join(OUT, "inventory.csv")
RAW = os.path.join(OUT, "course_raw.jsonl")

DROP_GENERATORS = {"deepseek"}


def main():
    df = pd.read_csv(INV)
    raw = {}
    with open(RAW, encoding="utf-8") as f:
        for line in f:
            d = json.loads(line)
            raw[d["id"]] = d

    def emit(name, sub, note):
        seen = {}
        rows = []
        for _, r in sub.sort_values(["source", "chapter", "problem", "path"]).iterrows():
            d = raw.get(r["id"])
            if d is None:
                continue
            key = r["sha1"]
            if key in seen:
                seen[key]["dupOf"].append(r["id"])
                continue
            rec = dict(d)
            rec["dupOf"] = []
            seen[key] = rec
            rows.append(rec)
        path = os.path.join(OUT, name)
        with open(path, "w", encoding="utf-8") as f:
            for rec in rows:
                f.write(json.dumps(rec, ensure_ascii=False) + "\n")
        print(f"{name:26s} n={len(rows):5d}  {note}")
        return rows

    df["generator"] = df["generator"].fillna("")
    base = df[~df["generator"].isin(DROP_GENERATORS)]

    full_cpp = base[(base["language"] == "cpp") & (base["kind"] == "complete")]
    frag_cpp = base[(base["language"] == "cpp") & (base["kind"].isin(["fragment", "partial"]))]
    only_c = base[(base["language"] == "c")]

    rows = emit("course_full_cpp.jsonl", full_cpp, "AI complete + SV human, C++")
    emit("course_frag_cpp.jsonl", frag_cpp, "gemini fragment/partial, C++")
    emit("course_all_c.jsonl", only_c, "ban C, chi doi chieu")

    # Thong ke
    agg = collections.Counter()
    for r in rows:
        agg[(r["source"], r["split"])] += 1
    print("\ntheo nguon/split (sau gop trung):")
    for k in sorted(agg):
        print(f"  {k[0]:34s} {k[1]:6s} {agg[k]:4d}")

    groups = collections.Counter(r["group"] for r in rows)
    print(f"\n{len(rows)} mau, {len(groups)} nhom bai, "
          f"{sum(1 for v in groups.values() if v > 1)} nhom co >1 mau")
    by_split = collections.Counter(r["split"] for r in rows)
    ai_by_split = collections.Counter(r["split"] for r in rows if str(r["label"]) == "1")
    print("split:", dict(by_split), "ai:", dict(ai_by_split))

    sel = {
        "dropGenerators": sorted(DROP_GENERATORS),
        "counts": {f"{k[0]}|{k[1]}": v for k, v in agg.items()},
        "rows": len(rows),
        "groups": len(groups),
        "bySplit": dict(by_split),
        "aiBySplit": dict(ai_by_split),
        "files": ["course_full_cpp.jsonl", "course_frag_cpp.jsonl", "course_all_c.jsonl"],
    }
    with open(os.path.join(OUT, "selection.json"), "w", encoding="utf-8") as f:
        json.dump(sel, f, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    main()
