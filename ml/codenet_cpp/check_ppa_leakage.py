"""Kiem tra ro ri train/test cua bo PPA (239 mau) o muc gan-trung.

Skeleton = bo comment/string, thay so va identifier bang ky hieu, bo whitespace.
Hai bai cung skeleton nghia la cung cau truc code (thuong la cung sinh vien
nop 2 ban chi khac ten bien/khoang trang).

Xuat: out/ppa_test_leaked_ids.txt (test id co ban gan-trung trong train)
      out/ppa_leakage.json (thong ke)
"""
import collections
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(HERE, "out")


def skeleton(code):
    c = re.sub(r"//[^\n]*|/\*.*?\*/", "", code, flags=re.S)
    c = re.sub(r'"(?:\\.|[^"\\])*"', '"S"', c)
    c = re.sub(r"'(?:\\.|[^'\\])*'", "'C'", c)
    c = re.sub(r"\b\d+\b", "N", c)
    c = re.sub(r"\b[A-Za-z_]\w*\b", "I", c)
    return re.sub(r"\s+", "", c)


def main():
    data = json.load(open(os.path.join(ROOT, "presentation", "Data", "data.json"), encoding="utf-8"))
    manifest = json.load(open(os.path.join(ROOT, "presentation", "Data", "split_manifest.json"),
                              encoding="utf-8"))
    split = {int(c): "train" for c in manifest["trainCodeIds"]}
    split.update({int(c): "test" for c in manifest["testCodeIds"]})

    rows = [json.loads(line) for line in open(os.path.join(OUT, "ppa_raw.jsonl"), encoding="utf-8")]
    groups = collections.defaultdict(list)
    for r in rows:
        groups[skeleton(r["code"])].append((r["id"], split[int(r["codeId"])], r["label"]))

    leaked = sorted({i for v in groups.values() if len({s for _, s, _ in v}) > 1
                     for i, s, _ in v if s == "test"})
    leaked_labels = collections.Counter(
        lab for v in groups.values() if len({s for _, s, _ in v}) > 1
        for i, s, lab in v if s == "test")
    per_split = collections.Counter(split[int(r["codeId"])] for r in rows)

    with open(os.path.join(OUT, "ppa_test_leaked_ids.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(leaked) + "\n")

    summary = {
        "samples": len(rows),
        "unique_skeletons": len(groups),
        "skeleton_groups_with_multiple_samples": sum(1 for v in groups.values() if len(v) > 1),
        "largest_skeleton_group": max(len(v) for v in groups.values()),
        "test_total": per_split["test"],
        "test_leaked": len(leaked),
        "test_leaked_by_label": dict(leaked_labels),
        "leaked_ids": leaked,
        "label_source": "actor_type trong DB (ai/human), gan theo ca assignment",
        "data_json_total": len(data),
    }
    with open(os.path.join(OUT, "ppa_leakage.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)
    print(json.dumps({k: v for k, v in summary.items() if k != "leaked_ids"}, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
