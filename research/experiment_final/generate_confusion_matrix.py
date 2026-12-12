#!/usr/bin/env python3
"""Generate the PPA three-outcome confusion matrix from audited test predictions.

Uses only Python's standard library. Run from any working directory:
    python research/experiment_final/generate_confusion_matrix.py
"""

from __future__ import annotations

import csv
from pathlib import Path
from xml.sax.saxutils import escape


HERE = Path(__file__).resolve().parent
PREDICTIONS_FILE = HERE / "05_test_predictions_34.csv"
EXPECTED_MATRIX_FILE = HERE / "06_confusion_matrix_3_outcomes.csv"
OUTPUT_SVG = HERE / "figures" / "confusion_matrix.svg"
OUTPUT_CSV = HERE / "figures" / "confusion_matrix_python.csv"

ACTUAL_CLASSES = ("Human", "AI")
PREDICTED_CLASSES = ("Human", "AI", "Trung gian")
PREDICTION_MAP = {
    "human": "Human",
    "ai": "AI",
    "trung gian": "Trung gian",
    "uncertain": "Trung gian",
}


def read_csv(path: Path) -> list[dict[str, str]]:
    with path.open("r", encoding="utf-8-sig", newline="") as file:
        return list(csv.DictReader(file))


def calculate_matrix(rows: list[dict[str, str]]) -> list[list[int]]:
    matrix = [[0 for _ in PREDICTED_CLASSES] for _ in ACTUAL_CLASSES]
    for row in rows:
        label = row["trueLabel"].strip()
        if label not in {"0", "1"}:
            raise ValueError(f"trueLabel không hợp lệ tại codeId={row.get('codeId')}: {label!r}")

        actual = "AI" if label == "1" else "Human"
        raw_prediction = row["prediction"].strip().lower()
        predicted = PREDICTION_MAP.get(raw_prediction)
        if predicted is None:
            raise ValueError(
                f"Nhãn dự đoán không hợp lệ tại codeId={row.get('codeId')}: {raw_prediction!r}"
            )

        matrix[ACTUAL_CLASSES.index(actual)][PREDICTED_CLASSES.index(predicted)] += 1
    return matrix


def validate_matrix(matrix: list[list[int]], expected_rows: list[dict[str, str]]) -> None:
    expected_map = {row["actual"]: row for row in expected_rows}
    if set(expected_map) != set(ACTUAL_CLASSES):
        raise ValueError("CSV ma trận kiểm toán phải có đúng hai hàng Human và AI.")

    expected = [
        [
            int(expected_map[actual]["predicted_Human"]),
            int(expected_map[actual]["predicted_AI"]),
            int(expected_map[actual]["predicted_Uncertain"]),
        ]
        for actual in ACTUAL_CLASSES
    ]
    if matrix != expected:
        raise ValueError(
            "Ma trận tính từ predictions không khớp CSV kiểm toán. "
            f"Tính được={matrix}; CSV kiểm toán={expected}"
        )


def write_matrix_csv(matrix: list[list[int]]) -> None:
    OUTPUT_CSV.parent.mkdir(parents=True, exist_ok=True)
    with OUTPUT_CSV.open("w", encoding="utf-8-sig", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["Nhãn thực tế", "Dự đoán Human", "Dự đoán AI", "Trung gian", "Tổng"])
        for actual, values in zip(ACTUAL_CLASSES, matrix):
            writer.writerow([actual, *values, sum(values)])


def build_svg(matrix: list[list[int]], sample_count: int) -> str:
    # Matplotlib-style annotated heatmap (Blues color map).
    width, height = 1040, 650
    left, top, cell_width, cell_height = 250, 170, 205, 135
    color_stops = (
        (0.0, "#ffffff"),
        (0.2, "#deebf7"),
        (0.4, "#9ecae1"),
        (0.6, "#6baed6"),
        (0.8, "#3182bd"),
        (1.0, "#08519c"),
    )
    human_count = sum(matrix[0])
    ai_count = sum(matrix[1])
    uncertain_count = sum(row[2] for row in matrix)
    maximum = max(max(row) for row in matrix) or 1

    def heat_color(value: int) -> str:
        ratio = value / maximum
        for index in range(1, len(color_stops)):
            upper_ratio, upper_color = color_stops[index]
            lower_ratio, lower_color = color_stops[index - 1]
            if ratio <= upper_ratio:
                fraction = (ratio - lower_ratio) / (upper_ratio - lower_ratio)
                channels = [
                    round(int(lower_color[offset:offset + 2], 16) * (1 - fraction)
                          + int(upper_color[offset:offset + 2], 16) * fraction)
                    for offset in (1, 3, 5)
                ]
                return "#" + "".join(f"{channel:02x}" for channel in channels)
        return color_stops[-1][1]

    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">',
        '<rect width="100%" height="100%" fill="#ffffff"/>',
        """<style>
          text{font-family:Arial,'DejaVu Sans',sans-serif;fill:#262626}
          .title{font-size:25px;font-weight:700}
          .subtitle{font-size:15px;fill:#555}
          .axis{font-size:17px}
          .header{font-size:16px}
          .number{font-size:31px;font-weight:600}
          .note{font-size:14px;fill:#555}
        </style>""",
        f'<text x="{width / 2}" y="42" text-anchor="middle" class="title">Confusion Matrix – Random Forest</text>',
        f'<text x="{width / 2}" y="70" text-anchor="middle" class="subtitle">Test set: {sample_count} samples | Actual labels vs predicted labels</text>',
        f'<text x="{left + 1.5 * cell_width}" y="125" text-anchor="middle" class="axis">Predicted label</text>',
        f'<text x="58" y="{top + cell_height}" text-anchor="middle" class="axis" transform="rotate(-90 58 {top + cell_height})">True label</text>',
    ]

    for column, label in enumerate(PREDICTED_CLASSES):
        x = left + column * cell_width + cell_width / 2
        parts.append(f'<text x="{x}" y="153" text-anchor="middle" class="header">{escape(label)}</text>')

    for row_index, actual in enumerate(ACTUAL_CLASSES):
        y = top + row_index * cell_height
        parts.append(
            f'<text x="{left - 24}" y="{y + cell_height / 2 + 6}" text-anchor="end" class="header">{actual}</text>'
        )
        for column_index, value in enumerate(matrix[row_index]):
            x = left + column_index * cell_width
            fill = heat_color(value)
            text_color = "#ffffff" if value / maximum >= 0.65 else "#262626"
            parts.append(
                f'<rect x="{x}" y="{y}" width="{cell_width}" height="{cell_height}" '
                f'fill="{fill}" stroke="#ffffff" stroke-width="2"/>'
            )
            parts.append(
                f'<text x="{x + cell_width / 2}" y="{y + cell_height / 2 + 11}" '
                f'text-anchor="middle" class="number" style="fill:{text_color}">{value}</text>'
            )

    # Vertical color bar, similar to Matplotlib's heatmap color scale.
    bar_x, bar_y, bar_width, bar_height = left + 3 * cell_width + 38, top, 22, 2 * cell_height
    for index in range(100):
        value = maximum * (1 - index / 99)
        parts.append(
            f'<rect x="{bar_x}" y="{bar_y + index * bar_height / 100:.2f}" '
            f'width="{bar_width}" height="{bar_height / 100 + 0.5:.2f}" fill="{heat_color(round(value))}" stroke="none"/>'
        )
    parts.extend([
        f'<text x="{bar_x + 34}" y="{bar_y + 8}" class="note">{maximum}</text>',
        f'<text x="{bar_x + 34}" y="{bar_y + bar_height + 4}" class="note">0</text>',
    ])

    note_y = top + 2 * cell_height + 58
    parts.extend(
        [
            f'<text x="{left}" y="{note_y}" class="note">Total: {sample_count} samples ({human_count} Human, {ai_count} AI); {uncertain_count} intermediate predictions.</text>',
            f'<text x="{left}" y="{note_y + 25}" class="note">Intermediate: 0.40 ≤ P(AI) &lt; 0.50. Rows are true labels; columns are predicted labels.</text>',
            f'<text x="{left}" y="{note_y + 50}" class="note">Source: 05_test_predictions_34.csv; validated against 06_confusion_matrix_3_outcomes.csv.</text>',
            "</svg>",
        ]
    )
    return "\n".join(parts) + "\n"


def main() -> None:
    rows = read_csv(PREDICTIONS_FILE)
    if not rows:
        raise ValueError("Không có dữ liệu dự đoán trong CSV.")

    matrix = calculate_matrix(rows)
    validate_matrix(matrix, read_csv(EXPECTED_MATRIX_FILE))
    total = sum(sum(row) for row in matrix)
    if total != len(rows):
        raise ValueError(f"Tổng ma trận ({total}) không bằng số dòng dự đoán ({len(rows)}).")

    OUTPUT_SVG.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_SVG.write_text(build_svg(matrix, total), encoding="utf-8")
    write_matrix_csv(matrix)

    print("ĐÃ TẠO MA TRẬN NHẦM LẪN BẰNG PYTHON")
    print("Hàng = nhãn thực tế; cột = nhãn dự đoán")
    print("             Human   AI   Trung gian")
    for label, values in zip(ACTUAL_CLASSES, matrix):
        print(f"{label:10} {values[0]:>6} {values[1]:>5} {values[2]:>11}   Tổng={sum(values)}")
    print(f"Tổng số mẫu: {total}")
    print(f"SVG: {OUTPUT_SVG}")
    print(f"CSV: {OUTPUT_CSV}")
    print("Đối chiếu CSV kiểm toán: KHỚP")


if __name__ == "__main__":
    main()
