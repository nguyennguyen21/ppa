import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const input = path.join(here, '05_test_predictions_34.csv');
const confusionInput = path.join(here, '06_confusion_matrix_3_outcomes.csv');
const metricsInput = path.join(here, '07_evaluation_metrics_all_34.csv');
const output = path.join(here, 'figures');
fs.mkdirSync(output, { recursive: true });

function parseCsvLine(line) {
  return [...line.matchAll(/"((?:[^"]|"")*)"|([^,]+)/g)]
    .map((m) => (m[1] ?? m[2] ?? '').replaceAll('""', '"'));
}

const lines = fs.readFileSync(input, 'utf8').trim().split(/\r?\n/);
const headers = parseCsvLine(lines.shift());
const rows = lines.map((line) => Object.fromEntries(
  parseCsvLine(line).map((value, index) => [headers[index], value]),
));
if (rows.length === 0) throw new Error('The test prediction CSV is empty.');
for (const row of rows) {
  if (!['0', '1'].includes(row.trueLabel) || !Number.isFinite(Number(row.pAI))) {
    throw new Error(`Invalid trueLabel/pAI in codeId=${row.codeId}`);
  }
}

function readCsv(file) {
  const [headerLine, ...dataLines] = fs.readFileSync(file, 'utf8').trim().split(/\r?\n/);
  const columns = parseCsvLine(headerLine);
  return dataLines.map((line) => Object.fromEntries(
    parseCsvLine(line).map((value, index) => [columns[index], value]),
  ));
}

const actualClasses = ['Human', 'AI'];
const predictedClasses = ['Human', 'AI', 'trung gian'];
const normalizePrediction = (value) => value === 'human' ? 'Human' : value === 'ai' ? 'AI' : 'trung gian';
const matrix = actualClasses.map((actual) => predictedClasses.map((predicted) =>
  rows.filter((r) => (r.trueLabel === '1' ? 'AI' : 'Human') === actual && normalizePrediction(r.prediction) === predicted).length,
));
const expectedRows = readCsv(confusionInput);
const expectedMatrix = [
  ['Human', 'AI'].map((actual) => {
    const expectedRow = expectedRows.find((r) => r.actual === actual);
    if (!expectedRow) throw new Error(`Missing ${actual} row in ${path.basename(confusionInput)}`);
    return ['predicted_Human', 'predicted_AI', 'predicted_Uncertain'].map((key) => Number(expectedRow[key]));
  }),
].flat();
if (JSON.stringify(matrix) !== JSON.stringify(expectedMatrix)) {
  throw new Error(`Confusion matrix does not match ${path.basename(confusionInput)}: ${JSON.stringify(matrix)}`);
}

const positives = rows.filter((r) => r.trueLabel === '1').length;
const negatives = rows.length - positives;
const sorted = [...rows].sort((a, b) => Number(b.pAI) - Number(a.pAI));
const roc = [{ threshold: 'above_max', fpr: 0, tpr: 0 }];
let tp = 0;
let fp = 0;
for (let i = 0; i < sorted.length;) {
  const score = Number(sorted[i].pAI);
  let j = i;
  while (j < sorted.length && Number(sorted[j].pAI) === score) {
    if (sorted[j].trueLabel === '1') tp++;
    else fp++;
    j++;
  }
  roc.push({ threshold: score, fpr: fp / negatives, tpr: tp / positives });
  i = j;
}
const auc = roc.slice(1).reduce((sum, point, index) => {
  const previous = roc[index];
  return sum + (point.fpr - previous.fpr) * (point.tpr + previous.tpr) / 2;
}, 0);
const metricRow = readCsv(metricsInput).find((r) => r.metric === 'AUC_ROC');
if (!metricRow) throw new Error(`AUC_ROC is missing from ${path.basename(metricsInput)}`);
const reportedAuc = Number(metricRow.value);
if (Math.abs(auc - reportedAuc) > 1e-9) {
  throw new Error(`ROC AUC ${auc} does not match recorded AUC ${reportedAuc}`);
}

const esc = (s) => String(s).replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
const matrixSvg = (() => {
  const w = 940, h = 570, left = 230, top = 145, cellW = 205, cellH = 112;
  const fills = [['#dcefe5', '#f7e5e3', '#fff1d6'], ['#f7e5e3', '#dcefe5', '#fff1d6']];
  let s = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
  <rect width="100%" height="100%" fill="#ffffff"/>
  <style>text{font-family:Arial,sans-serif;fill:#17212b}.title{font-size:25px;font-weight:700}.sub{font-size:15px;fill:#536170}.axis{font-size:17px;font-weight:700}.head{font-size:15px;font-weight:700}.num{font-size:30px;font-weight:700}.note{font-size:14px;fill:#536170}</style>
  <text x="${w/2}" y="43" text-anchor="middle" class="title">Ma trận nhầm lẫn – mô hình Random Forest</text>
  <text x="${w/2}" y="70" text-anchor="middle" class="sub">Tập kiểm tra: 34 mẫu | Có 3 trạng thái dự đoán</text>
  <text x="${left + 1.5*cellW}" y="112" text-anchor="middle" class="axis">Nhãn dự đoán</text>
  <text x="42" y="${top + cellH}" text-anchor="middle" class="axis" transform="rotate(-90 42 ${top + cellH})">Nhãn thực tế</text>`;
  predictedClasses.forEach((label, j) => {
    s += `<text x="${left + j*cellW + cellW/2}" y="${top-17}" text-anchor="middle" class="head">${esc(label)}</text>`;
  });
  actualClasses.forEach((label, i) => {
    s += `<text x="${left-20}" y="${top + i*cellH + cellH/2 + 6}" text-anchor="end" class="head">${label}</text>`;
    predictedClasses.forEach((_, j) => {
      const x = left + j*cellW, y = top + i*cellH;
      s += `<rect x="${x+2}" y="${y+2}" width="${cellW-4}" height="${cellH-4}" rx="8" fill="${fills[i][j]}" stroke="#cbd5df"/>`;
      s += `<text x="${x+cellW/2}" y="${y+cellH/2+10}" text-anchor="middle" class="num">${matrix[i][j]}</text>`;
    });
  });
  s += `<text x="${left}" y="${top+2*cellH+43}" class="note">Tổng: 34 mẫu (17 Human, 17 AI). “trung gian” là vùng xác suất AI từ 0,40 đến dưới 0,50.</text>
  <text x="${left}" y="${top+2*cellH+67}" class="note">Nguồn: 05_test_predictions_34.csv; nhãn dương là AI.</text></svg>`;
  return s;
})();

const rocSvg = (() => {
  const w = 800, h = 650, x0 = 105, y0 = 520, size = 430;
  const X = (v) => x0 + v*size;
  const Y = (v) => y0 - v*size;
  const poly = roc.map((p) => `${X(p.fpr).toFixed(2)},${Y(p.tpr).toFixed(2)}`).join(' ');
  let s = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
  <rect width="100%" height="100%" fill="#ffffff"/>
  <style>text{font-family:Arial,sans-serif;fill:#17212b}.title{font-size:24px;font-weight:700}.sub{font-size:15px;fill:#536170}.tick{font-size:13px;fill:#536170}.axis{font-size:16px;font-weight:700}.legend{font-size:15px}</style>
  <text x="400" y="42" text-anchor="middle" class="title">Đường cong ROC – mô hình Random Forest</text>
  <text x="400" y="69" text-anchor="middle" class="sub">Tập kiểm tra tách theo assignmentId: ${rows.length} mẫu (${positives} AI, ${negatives} Human)</text>`;
  for (let k=0;k<=10;k++) {
    const v=k/10;
    s += `<line x1="${X(v)}" y1="${Y(0)}" x2="${X(v)}" y2="${Y(1)}" stroke="#e5eaf0"/>`;
    s += `<line x1="${X(0)}" y1="${Y(v)}" x2="${X(1)}" y2="${Y(v)}" stroke="#e5eaf0"/>`;
    s += `<text x="${X(v)}" y="${y0+23}" text-anchor="middle" class="tick">${v.toFixed(1)}</text>`;
    s += `<text x="${x0-16}" y="${Y(v)+5}" text-anchor="end" class="tick">${v.toFixed(1)}</text>`;
  }
  s += `<line x1="${X(0)}" y1="${Y(0)}" x2="${X(1)}" y2="${Y(1)}" stroke="#9aa6b2" stroke-width="2" stroke-dasharray="8 7"/>
  <polyline points="${poly}" fill="none" stroke="#1769aa" stroke-width="4" stroke-linejoin="round" stroke-linecap="round"/>
  <line x1="${X(0)}" y1="${Y(0)}" x2="${X(1)}" y2="${Y(0)}" stroke="#17212b" stroke-width="2"/><line x1="${X(0)}" y1="${Y(0)}" x2="${X(0)}" y2="${Y(1)}" stroke="#17212b" stroke-width="2"/>
  <text x="${x0+size/2}" y="${y0+62}" text-anchor="middle" class="axis">False Positive Rate (FPR)</text>
  <text x="30" y="${y0-size/2}" text-anchor="middle" class="axis" transform="rotate(-90 30 ${y0-size/2})">True Positive Rate (TPR)</text>
  <line x1="${x0+20}" y1="590" x2="${x0+65}" y2="590" stroke="#1769aa" stroke-width="4"/><text x="${x0+75}" y="595" class="legend">ROC (AUC = ${auc.toFixed(4)})</text>
  <line x1="${x0+340}" y1="590" x2="${x0+385}" y2="590" stroke="#9aa6b2" stroke-width="2" stroke-dasharray="8 7"/><text x="${x0+395}" y="595" class="legend">Ngẫu nhiên</text></svg>`;
  return s;
})();

const importanceRows = readCsv(path.join(output, 'feature_importance_all.csv'));
if (importanceRows.length !== 54) {
  throw new Error(`Expected 54 permutation-importance rows, received ${importanceRows.length}`);
}
const importanceModelVersions = new Set(importanceRows.map((r) => r.model_version));
const importanceDatasetHashes = new Set(importanceRows.map((r) => r.dataset_hash));
if (importanceModelVersions.size !== 1 || !importanceModelVersions.has('20261128185037') ||
    importanceDatasetHashes.size !== 1 || !importanceDatasetHashes.has('03311bad39b3896d3ca444be93908119a9cc7a10551f152302e0da12315b36ad')) {
  throw new Error('Feature-importance file does not match the audited model/dataset version.');
}
const importanceTop = importanceRows.slice(0, 10).map((r) => ({
  feature: r.feature,
  score: Number(r.permutation_importance),
}));
const positiveImportance = importanceTop.filter((r) => r.score > 0);
const importanceLabels = {
  modernCppFeatureCount: 'Số đặc trưng C++ hiện đại',
  ioStatementCount: 'Số câu lệnh vào/ra',
};
const importanceSvg = (() => {
  const w = 1100, h = 570, left = 360, right = 120, top = 145, rowH = 112;
  const plotW = w - left - right;
  const maxValue = Math.max(0.01, ...positiveImportance.map((r) => r.score)) * 1.12;
  let s = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
  <rect width="100%" height="100%" fill="#ffffff"/>
  <style>text{font-family:Arial,sans-serif;fill:#17212b}.title{font-size:25px;font-weight:700}.sub{font-size:15px;fill:#536170}.label{font-size:17px}.value{font-size:16px;font-weight:700}.axis{font-size:14px;fill:#536170}.note{font-size:14px;fill:#536170}</style>
  <text x="${w/2}" y="43" text-anchor="middle" class="title">Độ quan trọng đặc trưng – Permutation Importance</text>
  <text x="${w/2}" y="72" text-anchor="middle" class="sub">Mô hình ${[...importanceModelVersions][0]} | 54 đặc trưng | Tập kiểm tra: 34 mẫu | 3 lần hoán vị mỗi đặc trưng</text>`;
  for (let tick = 0; tick <= 4; tick++) {
    const value = maxValue * tick / 4;
    const x = left + plotW * tick / 4;
    s += `<line x1="${x}" y1="${top-18}" x2="${x}" y2="${top+rowH*2-14}" stroke="#e5eaf0"/>`;
    s += `<text x="${x}" y="${top+rowH*2+16}" text-anchor="middle" class="axis">${value.toFixed(2)}</text>`;
  }
  positiveImportance.forEach((item, i) => {
    const y = top + i*rowH;
    const barW = plotW * item.score / maxValue;
    const label = importanceLabels[item.feature] ?? item.feature;
    s += `<text x="${left-18}" y="${y+30}" text-anchor="end" class="label">${esc(label)}</text>`;
    s += `<rect x="${left}" y="${y}" width="${barW}" height="48" rx="6" fill="#2878b5"/>`;
    s += `<text x="${left+barW+12}" y="${y+31}" class="value">${item.score.toFixed(4)}</text>`;
  });
  s += `<text x="${left+plotW/2}" y="${top+rowH*2+54}" text-anchor="middle" class="axis">Mức giảm Accuracy sau khi hoán vị đặc trưng</text>
  <text x="${w/2}" y="${h-48}" text-anchor="middle" class="note">Trong 54 đặc trưng: 2 điểm dương, 48 điểm bằng 0 và 4 điểm âm.</text>
  <text x="${w/2}" y="${h-25}" text-anchor="middle" class="note">Điểm âm nghĩa là hoán vị làm Accuracy tăng; kết quả chỉ để diễn giải trên tập Test.</text></svg>`;
  return s;
})();

const workflowSvg = (() => {
  const w = 1500, h = 1740;
  const box = (x, y, width, height, title, lines, fill = '#f5f8fb') => {
    let out = `<rect x="${x}" y="${y}" width="${width}" height="${height}" rx="18" fill="${fill}" stroke="#60758a" stroke-width="2"/>`;
    out += `<text x="${x+width/2}" y="${y+34}" text-anchor="middle" class="head">${esc(title)}</text>`;
    lines.forEach((line, i) => { out += `<text x="${x+width/2}" y="${y+66+i*27}" text-anchor="middle" class="body">${esc(line)}</text>`; });
    return out;
  };
  const arrow = (d) => `<path d="${d}" class="arrow"/>`;
  let s = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
  <defs><marker id="arrow" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto"><path d="M0,0 L0,6 L9,3 z" fill="#60758a"/></marker></defs>
  <rect width="100%" height="100%" fill="#ffffff"/>
  <style>text{font-family:Arial,sans-serif;fill:#17212b}.title{font-size:29px;font-weight:700}.head{font-size:21px;font-weight:700}.body{font-size:17px}.note{font-size:15px;fill:#536170}.section{font-size:19px;font-weight:700;fill:#31516b}.arrow{stroke:#60758a;stroke-width:3;fill:none;marker-end:url(#arrow)}.dash{stroke-dasharray:8 7}</style>
  <text x="750" y="42" text-anchor="middle" class="title">Workflow vận hành hệ thống PPA – nhận diện mã nguồn do AI sinh</text>`;

  s += box(390, 75, 720, 115, 'Khởi động hệ thống', ['WekaClassificationService nạp model_bundle.weka', 'Nếu model chưa sẵn sàng, kết quả phân loại trả về unknown'], '#edf4fb');
  s += arrow('M750 190 V230');
  s += box(330, 235, 840, 120, '1. Người dùng tải mã nguồn lên', ['POST /api/v1/snippets/upload – gửi tệp hoặc tệp ZIP', 'Kèm assignmentId và thông tin người nộp / nhãn nếu có'], '#edf4fb');
  s += arrow('M750 355 V395');
  s += box(330, 400, 840, 145, '2. Tiếp nhận và kiểm tra dữ liệu', ['Kiểm tra tệp rỗng, phần mở rộng và giới hạn dung lượng', 'Giải nén ZIP; đọc nội dung UTF-8; nhận diện ngôn ngữ', 'Chuẩn hóa nội dung, tạo Actor và lưu CodeSnippet trạng thái pending'], '#f5f8fb');
  s += arrow('M750 545 V585');
  s += box(330, 590, 840, 125, '3. Bộ xử lý nền lấy các snippet pending', ['SnippetProcessingOrchestrator xử lý từng snippet trong transaction riêng', 'Nếu một snippet lỗi, cập nhật trạng thái failed mà không dừng toàn bộ lô'], '#f5f8fb');
  s += arrow('M750 715 V755');
  s += box(245, 760, 1010, 175, '4. Phân tích và lưu dữ liệu dẫn xuất', ['Tính CodeFeatureMetrics và các chỉ số nâng cao từ mã nguồn', 'Sinh Winnowing fingerprints; phân tích và lưu AST; token hóa mã nguồn', 'Cập nhật snippet thành processed và lưu kết quả phân tích'], '#eef7f1');
  s += arrow('M750 935 V975');
  s += box(245, 980, 1010, 145, '5. Hậu xử lý sau khi transaction commit', ['Chạy nền: nhận diện thuật toán khi cần và phân loại nguồn gốc AI/Human', 'Các bước hậu xử lý không làm rollback dữ liệu snippet đã lưu'], '#f5f8fb');

  // Tách hai nhánh thực thi sau khi snippet đã được lưu.
  s += arrow('M750 1125 V1160 H390 V1195');
  s += arrow('M750 1160 H1110 V1195');
  s += box(65, 1200, 650, 205, '5a. Phân loại nguồn gốc ở mức tệp', ['Đọc CodeFeatureMetrics → tạo vector 78 đặc trưng', 'Ánh xạ theo tên đặc trưng mà model đang sử dụng', 'RF 300 cây + RF 150 cây: lấy trung bình xác suất', 'P(AI) ≤ 0,40: Human | 0,40–<0,50: trung gian', 'P(AI) ≥ 0,50: AI; lưu nhãn, P(AI), modelVersion'], '#eef7f1');
  s += box(785, 1200, 650, 205, '5b. Các tác vụ hậu xử lý khác', ['Nhận diện thuật toán bằng dịch vụ LLM khi cần', 'Phát hiện token-clone theo assignment ở luồng nền', 'Làm mới TF-IDF phục vụ phân tích tương đồng', 'Đẩy tiến trình xử lý về giao diện qua SSE'], '#fff7e9');
  s += arrow('M390 1405 V1450 H750 V1480');
  s += arrow('M1110 1405 V1450 H750');
  s += box(330, 1485, 840, 105, '6. Trả kết quả cho giao diện', ['Truy vấn kết quả phân loại đã lưu; hiển thị nhãn, xác suất và thông tin phân tích'], '#edf4fb');
  s += arrow('M750 1590 V1620');
  s += box(330, 1625, 840, 90, '7. Tô sáng dòng nghi vấn (khi người dùng yêu cầu)', ['Hiện tại dùng heuristic kết hợp P(AI) cấp tệp; line-level ML đang tắt'], '#fff7e9');
  s += `<text x="750" y="1732" text-anchor="middle" class="note">Lưu ý: phát hiện nguồn gốc AI ở mức tệp dùng Weka; tô sáng dòng là chức năng riêng và hiện không dùng mô hình ML cấp dòng.</text></svg>`;
  return s;
})();

// Quy trình riêng cho thí nghiệm nhận diện AI trên tập Test đã có nhãn.
// Nhãn thật chỉ được dùng ở bước đối chiếu/đánh giá, không đi vào mô hình dự đoán.
const testAiWorkflowSvg = (() => {
  const w = 1500, h = 1580;
  const box = (x, y, width, height, title, lines, fill = '#f5f8fb') => {
    let out = `<rect x="${x}" y="${y}" width="${width}" height="${height}" rx="16" fill="${fill}" stroke="#60758a" stroke-width="2"/>`;
    out += `<text x="${x + width / 2}" y="${y + 34}" text-anchor="middle" class="head">${esc(title)}</text>`;
    lines.forEach((line, i) => { out += `<text x="${x + width / 2}" y="${y + 66 + i * 27}" text-anchor="middle" class="body">${esc(line)}</text>`; });
    return out;
  };
  const arrow = (d, dashed = false) => `<path d="${d}" class="arrow${dashed ? ' dashed' : ''}"/>`;
  const testHuman = rows.filter((r) => r.trueLabel === '0').length;
  const testAi = rows.filter((r) => r.trueLabel === '1').length;
  const uncertain = rows.filter((r) => normalizePrediction(r.prediction) === 'trung gian').length;
  const aiPredicted = rows.filter((r) => normalizePrediction(r.prediction) === 'AI').length;
  const humanPredicted = rows.filter((r) => normalizePrediction(r.prediction) === 'Human').length;
  const metric = (name) => Number(readCsv(metricsInput).find((r) => r.metric === name)?.value);
  const fmt = (value) => (value * 100).toFixed(2) + '%';
  let s = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
  <defs><marker id="arrow-test" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto"><path d="M0,0 L0,6 L9,3 z" fill="#60758a"/></marker></defs>
  <rect width="100%" height="100%" fill="#ffffff"/>
  <style>text{font-family:Arial,sans-serif;fill:#17212b}.title{font-size:29px;font-weight:700}.head{font-size:21px;font-weight:700}.body{font-size:17px}.note{font-size:15px;fill:#536170}.arrow{stroke:#60758a;stroke-width:3;fill:none;marker-end:url(#arrow-test)}.dashed{stroke-dasharray:8 7}.smallhead{font-size:18px;font-weight:700}</style>
  <text x="750" y="42" text-anchor="middle" class="title">Quy trình nhận diện mã nguồn AI trên tập Test đã gán nhãn</text>`;

  s += box(360, 75, 780, 120, 'Tập dữ liệu đã gán nhãn và chia độc lập', [
    `Tổng 239 mẫu: Train 205 mẫu | Test ${rows.length} mẫu`,
    `Tập Test: ${testHuman} Human và ${testAi} AI; tách theo assignmentId`,
    'Không trùng assignmentId, codeId và mã băm nội dung với Train'
  ], '#edf4fb');
  s += arrow('M750 195 V235');
  s += box(360, 240, 780, 125, 'Mô hình đã huấn luyện – chỉ dùng để dự đoán', [
    '54/78 đặc trưng theo schema của model; không chọn lọc lại trên Test',
    'RF 300 cây + RF 150 cây: trung bình hai phân phối xác suất',
    'RF 100 cây là baseline, không tham gia xác suất dự đoán cuối'
  ], '#eef7f1');

  // Nhãn thật đi theo nhánh riêng, chỉ nhập vào phép đánh giá sau dự đoán.
  s += arrow('M750 365 V405');
  s += box(360, 410, 780, 120, 'Dữ liệu mã nguồn của 34 mẫu Test', [
    'Đưa mã nguồn qua cùng quy trình trích xuất vector đặc trưng',
    'Ánh xạ vector theo đúng 54 đặc trưng mà mô hình đã học'
  ], '#f5f8fb');
  s += arrow('M750 530 V570');
  s += box(360, 575, 780, 120, 'Dự đoán xác suất trên từng mẫu', [
    'Mô hình trả về pAI và pHuman cho từng mẫu Test',
    'pAI = trung bình xác suất từ RF 300 cây và RF 150 cây'
  ], '#f5f8fb');
  s += arrow('M750 695 V735');
  s += box(300, 740, 900, 145, 'Áp dụng ngưỡng phân loại đã cố định', [
    'pAI ≥ 0,50  →  AI',
    '0,40 < pAI < 0,50  →  Trung gian / chưa kết luận',
    'pAI ≤ 0,40  →  Human',
    `Kết quả: ${aiPredicted} AI | ${humanPredicted} Human | ${uncertain} trung gian`
  ], '#fff7e9');

  // Hai nhánh hội tụ sau khi đã sinh dự đoán: dự đoán của mô hình và nhãn thật.
  s += arrow('M750 885 V925 H390 V960');
  s += arrow('M750 925 H1110 V960', true);
  s += box(65, 965, 650, 120, 'Nhánh A – Kết quả dự đoán', [
    'Lưu pAI liên tục và nhãn dự đoán AI / Human / trung gian',
    'Không dùng nhãn thật để điều chỉnh dự đoán'
  ], '#eef7f1');
  s += box(785, 965, 650, 120, 'Nhánh B – Nhãn thực tế', [
    `Đọc nhãn đã biết của ${testHuman} mẫu Human và ${testAi} mẫu AI`,
    'Chỉ sử dụng để đối chiếu sau khi mô hình dự đoán xong'
  ], '#edf4fb');
  s += arrow('M390 1085 V1125 H750 V1150');
  s += arrow('M1110 1085 V1125 H750');
  s += box(300, 1155, 900, 155, 'Đối chiếu và đánh giá trên toàn bộ tập Test', [
    `Ma trận nhầm lẫn: Human → Human ${matrix[0][0]}, AI ${matrix[0][1]}, trung gian ${matrix[0][2]}`, 
    `AI → Human ${matrix[1][0]}, AI ${matrix[1][1]}, trung gian ${matrix[1][2]}`,
    `Precision AI ${fmt(metric('Precision_AI'))} | Recall AI ${fmt(metric('Recall_AI'))} | F1 AI ${fmt(metric('F1_AI'))}`,
    `FPR ${fmt(metric('FPR'))} | Accuracy nghiêm ngặt ${fmt(metric('Accuracy_strict'))} | Coverage ${fmt(metric('Coverage'))}`
  ], '#f5f8fb');
  s += arrow('M750 1310 V1345');
  s += box(180, 1350, 1140, 145, 'Phân tích bổ sung và báo cáo', [
    `ROC-AUC = ${metric('AUC_ROC').toFixed(4)} – tính từ pAI liên tục của cả ${rows.length} mẫu, kể cả mẫu trung gian`,
    'Permutation Importance: hoán vị từng đặc trưng 3 lần trên Test để diễn giải, không dùng để huấn luyện/chọn đặc trưng',
    'Kết quả được tổng hợp thành ma trận nhầm lẫn, chỉ số đánh giá và biểu đồ'
  ], '#edf4fb');
  s += `<text x="750" y="1535" text-anchor="middle" class="note">Lưu ý phương pháp: tập Test chỉ dùng đánh giá độc lập; không đưa nhãn Test vào huấn luyện, chọn đặc trưng hay hiệu chỉnh ngưỡng.</text>
  <text x="750" y="1558" text-anchor="middle" class="note">Giới hạn: tập Test gồm 2 assignment thuần lớp (một Human, một AI), do đó cần thận trọng khi khái quát sang bài tập khác.</text></svg>`;
  return s;
})();

fs.writeFileSync(path.join(output, 'confusion_matrix.svg'), matrixSvg, 'utf8');
fs.writeFileSync(path.join(output, 'roc_curve.svg'), rocSvg, 'utf8');
fs.writeFileSync(path.join(output, 'workflow_experiment.svg'), workflowSvg, 'utf8');
fs.writeFileSync(path.join(output, 'ai_detection_test_labeled.svg'), testAiWorkflowSvg, 'utf8');
fs.writeFileSync(path.join(output, 'feature_importance.svg'), importanceSvg, 'utf8');
fs.writeFileSync(path.join(output, 'roc_curve_points.csv'), [
  'threshold_pAI,FPR,TPR',
  ...roc.map((point) => `${point.threshold ?? ''},${point.fpr.toFixed(12)},${point.tpr.toFixed(12)}`),
].join('\n') + '\n', 'utf8');
fs.writeFileSync(path.join(output, 'chart_metrics.txt'), [
  `Samples: ${rows.length}`, `AI positives: ${positives}`, `Human negatives: ${negatives}`,
  `Confusion matrix rows [Human, AI], columns [Human, AI, Uncertain]: ${JSON.stringify(matrix)}`,
  `ROC AUC (computed from all pAI scores): ${auc.toFixed(12)}`,
  `ROC AUC (recorded in metrics CSV): ${reportedAuc}`,
  'ROC uses the continuous pAI score for every test sample; it does not use the uncertain label.',
  `Permutation importance baseline accuracy: ${importanceRows[0].baseline_accuracy}`,
  `Permutation importance counts: positive=${importanceRows.filter((r) => Number(r.permutation_importance) > 0).length}, zero=${importanceRows.filter((r) => Number(r.permutation_importance) === 0).length}, negative=${importanceRows.filter((r) => Number(r.permutation_importance) < 0).length}`,
  `Top permutation importance: ${importanceRows.slice(0, 2).map((r) => `${r.feature}=${r.permutation_importance}`).join('; ')}`,
].join('\n') + '\n', 'utf8');
console.log(`Created ${path.join(output, 'confusion_matrix.svg')}`);
console.log(`Created ${path.join(output, 'roc_curve.svg')}`);
console.log(`Created ${path.join(output, 'workflow_experiment.svg')}`);
console.log(`Created ${path.join(output, 'ai_detection_test_labeled.svg')}`);
console.log(`Created ${path.join(output, 'feature_importance.svg')}`);
console.log(`Verified AUC=${auc.toFixed(12)} against recorded ${reportedAuc}`);
