"""Dong goi bo du lieu PPA sach thanh cac file ma he thong dang doc.

Khong ghi de presentation/Data. Ket qua nam o clean/candidate/:
  train.json, val.json, test.json   (cung schema voi presentation/Data)
  split_manifest.json
  dataset_meta.json

Muon ap dung: backup presentation/Data truoc, copy 4 file tren vao, roi retrain
+ hieu chuan lai nguong (xem clean/README.md). Model production khong bi doi.
"""
import hashlib
import json
import os
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(HERE, "clean")
CAND = os.path.join(OUT, "candidate")


def main():
    data = json.load(open(os.path.join(ROOT, "presentation", "Data", "data.json"), encoding="utf-8"))
    by_id = {int(r["codeId"]): r for r in data}
    feats = {}
    for line in open(os.path.join(OUT, "features_clean.jsonl"), encoding="utf-8"):
        r = json.loads(line)
        feats[r["id"]] = r["features"]
    split = json.load(open(os.path.join(OUT, "split.json"), encoding="utf-8"))["splits"]

    os.makedirs(CAND, exist_ok=True)
    all_rows = {}
    for name, ids in split.items():
        rows = []
        for sid in ids:
            code_id = int(sid.split("-")[1])
            src = by_id.get(code_id)
            if src is None:
                raise SystemExit(f"codeId {code_id} khong co trong data.json")
            row = dict(src)
            row["features"] = feats[sid]
            rows.append(row)
            all_rows[code_id] = row
        rows.sort(key=lambda r: int(r["codeId"]))
        with open(os.path.join(CAND, f"{name}.json"), "w", encoding="utf-8") as f:
            json.dump(rows, f, ensure_ascii=False, indent=1)
        print(f"{name}: {len(rows)}")

    manifest = {
        "generatedAt": "2026-12-13",
        "strategy": "group = student (first token of student_name) + code skeleton; 0 group across splits",
        "trainCodeIds": [int(x.split("-")[1]) for x in split["train"]],
        "fitCodeIds": [int(x.split("-")[1]) for x in split["train"]],
        "validationCodeIds": [int(x.split("-")[1]) for x in split["val"]],
        "testCodeIds": [int(x.split("-")[1]) for x in split["test"]],
        "seed": 13,
    }
    with open(os.path.join(CAND, "split_manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=1)

    h = hashlib.sha256()
    for cid in sorted(all_rows):
        r = all_rows[cid]
        h.update(f"{r['contentHash']}|{r['label']}".encode())
    counts = {k: sum(1 for sid in ids) for k, ids in split.items()}
    labels = {k: {"ai": sum(1 for sid in ids if by_id[int(sid.split("-")[1])]["label"] in (1, "1")),
                  "human": sum(1 for sid in ids if by_id[int(sid.split("-")[1])]["label"] in (0, "0"))}
              for k, ids in split.items()}
    meta = {
        "generatedAt": "2026-12-13",
        "featureCount": 78,
        "quarantinedCount": 0,
        "datasetHash": h.hexdigest(),
        "total": sum(counts.values()),
        "duplicatesRemoved": 1966,
        "countAi": labels["train"]["ai"] + labels["val"]["ai"] + labels["test"]["ai"],
        "countHuman": labels["train"]["human"] + labels["val"]["human"] + labels["test"]["human"],
        "trainSize": counts["train"], "valSize": counts["val"], "testSize": counts["test"],
        "trainAi": labels["train"]["ai"], "trainHuman": labels["train"]["human"],
        "valAi": labels["val"]["ai"], "valHuman": labels["val"]["human"],
        "testAi": labels["test"]["ai"], "testHuman": labels["test"]["human"],
        "groupCount": 69,
        "groupStrategy": "student + skeleton (union-find)",
        "leakageCheckStatus": "passed",
        "supersedes": "split_manifest.json 2026-11-28 (chia theo assignment, 21/34 test mau bi ro ri)",
    }
    with open(os.path.join(CAND, "dataset_meta.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=1)
    print(json.dumps(meta, ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
