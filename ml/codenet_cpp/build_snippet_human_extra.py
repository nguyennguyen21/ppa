# -*- coding: utf-8 -*-
"""
Bo sung "human ngan that" tu CodeNet: chi lay chuong trinh <= 60 dong, bo main,
giu cac ham con lai -> cung don vi voi snippet LeetCode (ham, khong main).

Muc dich: tra loi cau hoi "them human ngan that co cuu duoc diem mu manh AI khong".
Ghi snippet/snip_cn.jsonl (label 0).
"""
import os
import sys
import json

sys.stdout.reconfigure(encoding="utf-8")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from build_snippet_set import extract_functions, clean_snippet, skeleton, sha  # noqa: E402

BASE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(BASE, "snippet")
RAW = os.path.join(BASE, "out", "codenet_cpp_raw.jsonl")


def main():
    rows, seen, dropped = [], set(), {"no_func": 0, "long": 0, "dup": 0}
    with open(RAW, encoding="utf-8") as f:
        for line in f:
            if not line.strip():
                continue
            d = json.loads(line)
            code = d["code"]
            if code.count("\n") + 1 > 60:
                dropped["long"] += 1
                continue
            funcs = extract_functions(code, drop_main=True)
            sn = clean_snippet(funcs)
            if not sn:
                dropped["no_func"] += 1
                continue
            sk = sha(skeleton(sn))
            if sk in seen:
                dropped["dup"] += 1
                continue
            seen.add(sk)
            rows.append({
                "id": "snip-" + d["id"], "language": "cpp", "label": "0",
                "source": "SNIP_CN", "group": d.get("group", d["id"]),
                "split": d.get("split", "train"), "code": sn,
            })

    path = os.path.join(OUT, "snip_cn.jsonl")
    with open(path, "w", encoding="utf-8") as f:
        for r in rows:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")
    print(f"snip_cn.jsonl n={len(rows)} dropped={dropped}")


if __name__ == "__main__":
    main()
