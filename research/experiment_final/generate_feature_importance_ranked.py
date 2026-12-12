#!/usr/bin/env python3
"""Create the ranked feature-importance figure from the audited PPA results.

The two requested features are deliberately excluded from the figure.  The
remaining importance values are not modified or recomputed: this script reads
the measured permutation-importance CSV produced from the saved PPA model.

Run from the PPA root:
    python research/experiment_final/generate_feature_importance_ranked.py
"""

from __future__ import annotations

import csv
import json
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np


HERE = Path(__file__).resolve().parent
CSV_PATH = HERE / "figures" / "feature_importance_all.csv"
CONFIG_PATH = HERE / "04_model_configuration.json"
OUTPUT_PATH = HERE / "figures" / "feature_importance_ranked.svg"

EXCLUDED = {"modernCppFeatureCount", "ioStatementCount"}
DISPLAY_NAMES = {
    "averageLineLength": "Độ dài dòng trung bình",
    "nestingDepthAvg": "Độ sâu lồng nhau trung bình",
    "nestingDepthMax": "Độ sâu lồng nhau tối đa",
    "indentationConsistency": "Tính nhất quán thụt lề",
    "functionNamingConsistency": "Tính nhất quán đặt tên hàm",
    "variableNamingConsistency": "Tính nhất quán đặt tên biến",
    "classNamingConsistency": "Tính nhất quán đặt tên lớp",
    "constantNamingConsistency": "Tính nhất quán đặt tên hằng",
    "blankLineRatio": "Tỷ lệ dòng trống",
    "identifierEntropy": "Entropy định danh",
    "indentationVariance": "Phương sai thụt lề",
    "functionLengthStdDev": "Độ lệch chuẩn độ dài hàm",
}


def main() -> None:
    with CSV_PATH.open("r", encoding="utf-8-sig", newline="") as file:
        rows = list(csv.DictReader(file))
    if not rows:
        raise RuntimeError(f"Không có dữ liệu: {CSV_PATH}")

    with CONFIG_PATH.open("r", encoding="utf-8") as file:
        config = json.load(file)

    model_versions = {row["model_version"] for row in rows}
    dataset_hashes = {row["dataset_hash"] for row in rows}
    if model_versions != {str(config["modelVersion"])}:
        raise RuntimeError("Model version trong CSV không khớp cấu hình thực nghiệm.")
    if dataset_hashes != {config["datasetHash"]}:
        raise RuntimeError("Dataset hash trong CSV không khớp cấu hình thực nghiệm.")

    all_features = {row["feature"] for row in rows}
    if not EXCLUDED.issubset(all_features):
        raise RuntimeError("Không tìm thấy đủ hai đặc trưng cần loại trong CSV nguồn.")

    remaining = [
        {**row, "importance": float(row["permutation_importance"])}
        for row in rows
        if row["feature"] not in EXCLUDED
    ]
    if len(remaining) != 52:
        raise RuntimeError(f"Mong đợi 52 đặc trưng sau khi loại, nhận được {len(remaining)}.")

    # Preserve the measured order for ties.  The first eight zero-score rows
    # are examples from the tied group, not eight uniquely ranked features.
    remaining.sort(key=lambda row: (-row["importance"], int(row["rank"])))
    zero_rows = [row for row in remaining if np.isclose(row["importance"], 0.0)]
    negative_rows = [row for row in remaining if row["importance"] < 0.0]
    positive_rows = [row for row in remaining if row["importance"] > 0.0]
    if positive_rows:
        raise RuntimeError(
            "CSV đã thay đổi: còn đặc trưng có importance dương; cần xem xét lại cách chọn hình."
        )
    if len(zero_rows) != 48 or len(negative_rows) != 4:
        raise RuntimeError(
            f"Phân bố importance khác kiểm toán: zero={len(zero_rows)}, "
            f"negative={len(negative_rows)}. Không tự động vẽ hình."
        )

    shown = zero_rows[:8] + negative_rows
    labels = [DISPLAY_NAMES.get(row["feature"], row["feature"]) for row in shown]
    values = [row["importance"] for row in shown]
    colors = ["#8aa6c1" if value == 0 else "#d97757" for value in values]

    plt.rcParams.update({
        "font.family": "DejaVu Sans",
        "font.size": 10,
        "axes.titlesize": 16,
        "axes.labelsize": 11,
        "svg.fonttype": "none",
    })
    fig, ax = plt.subplots(figsize=(12.5, 8.0), constrained_layout=False)
    fig.subplots_adjust(left=0.34, right=0.94, top=0.82, bottom=0.20)
    y = np.arange(len(shown))
    ax.barh(y, values, color=colors, height=0.66, edgecolor="none")
    ax.set_yticks(y, labels)
    ax.invert_yaxis()
    ax.axvline(0, color="#374151", linewidth=1.1)
    ax.set_xlim(-0.04, 0.015)
    ax.set_xlabel("Mức thay đổi Accuracy sau khi hoán vị đặc trưng")
    ax.set_title("Độ quan trọng của các đặc trưng còn lại", pad=18, weight="bold")
    ax.grid(axis="x", linestyle="--", linewidth=0.6, alpha=0.35)
    ax.set_axisbelow(True)
    ax.spines[["top", "right", "left"]].set_visible(False)
    ax.spines["bottom"].set_color("#9ca3af")
    ax.tick_params(axis="y", length=0, pad=9)
    ax.xaxis.set_major_formatter(plt.FuncFormatter(lambda x, _: f"{x:.3f}".replace(".", ",")))

    for index, value in enumerate(values):
        if value < 0:
            ax.text(value - 0.001, index, f"{value:.4f}".replace(".", ","),
                    va="center", ha="right", fontsize=9, color="#9a3412")
        else:
            ax.text(0.0008, index, "0,0000", va="center", ha="left",
                    fontsize=9, color="#334155")

    fig.text(
        0.5, 0.925,
        "Đã loại modernCppFeatureCount và ioStatementCount | "
        f"Model {config['modelVersion']} | Tập kiểm tra: 34 mẫu | 3 lần hoán vị/đặc trưng",
        ha="center", fontsize=10, color="#475569",
    )
    fig.text(
        0.34, 0.105,
        "Trong 52 đặc trưng còn lại: 48 đồng hạng ở mức 0; 4 có điểm âm; "
        "không có điểm dương. Hiển thị 8 đại diện thuộc nhóm đồng hạng và cả 4 điểm âm.",
        ha="left", fontsize=9, color="#475569",
    )
    fig.text(
        0.34, 0.068,
        "Điểm âm nghĩa là Accuracy tăng sau hoán vị trong phép đo này. "
        "Kết quả thăm dò trên Test nhỏ, không phải căn cứ chọn đặc trưng.",
        ha="left", fontsize=9, color="#475569",
    )

    OUTPUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    fig.savefig(OUTPUT_PATH, format="svg", bbox_inches="tight", facecolor="white")
    plt.close(fig)

    print("ĐÃ TẠO BIỂU ĐỒ FEATURE IMPORTANCE BẰNG PYTHON/MATPLOTLIB")
    print(f"Nguồn: {CSV_PATH}")
    print(f"Model: {config['modelVersion']} | Test: {config['testSamples']} mẫu")
    print("Đã loại: modernCppFeatureCount, ioStatementCount")
    print(f"Còn lại: {len(remaining)} đặc trưng | 0 dương, 48 bằng 0, 4 âm")
    print(f"SVG: {OUTPUT_PATH}")


if __name__ == "__main__":
    main()
