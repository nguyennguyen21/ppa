import json, os, sys
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(HERE, "out")
os.makedirs(OUT, exist_ok=True)
data = json.load(open(os.path.join(ROOT, "presentation", "Data", "data.json"), encoding="utf-8"))
split = json.load(open(os.path.join(ROOT, "presentation", "Data", "split_manifest.json"), encoding="utf-8"))
train, test = set(split["trainCodeIds"]), set(split["testCodeIds"])
with open(os.path.join(OUT, "ppa_features_old.jsonl"), "w", encoding="utf-8") as f:
    for r in data:
        cid = int(r["codeId"])
        rec = {
            "id": f"ppa-{cid}", "codeId": cid, "label": int(r["label"]),
            "group": str(r.get("assignmentId") or f"code-{cid}"),
            "source": "PPA", "split": "test" if cid in test else "train",
            "features": r["features"],
        }
        f.write(json.dumps(rec, ensure_ascii=False) + "\n")
print("ppa old features:", len(data), "train:", len(train), "test:", len(test))
