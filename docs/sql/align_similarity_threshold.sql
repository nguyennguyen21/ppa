-- =====================================================================
-- Dong bo nguong sao chep giua ung dung va DB.
--
-- Van de P0: ung dung dung similarity.plagiarism-threshold = 0.60, trong khi
-- threshold_config (duoc trigger trg_validate_threshold dung khi INSERT vao
-- similarity_results) dang dat 0.75 cho nhieu phuong phap. Cung mot cap
-- snippet co the duoc app ket luan "sao chep" nhung DB ghi threshold_passed=0.
--
-- Script nay CHI DUOC CHAY THU CONG boi nguoi co quyen DB, sau khi da backup.
-- Khong co bat ky migration tu dong nao chay file nay.
--
-- Truoc khi chay:
--   mysqldump -u root -p code_plagiarism_db --result-file=backups/before_threshold_align.sql
--
-- Sau khi chay: khoi dong lai ung dung de cache/trang thai doc moi.
-- =====================================================================

-- 1) Xem gia tri hien tai.
SELECT config_id, method_name, threshold_value, min_threshold, max_threshold, is_active
FROM threshold_config
ORDER BY config_id;

-- 2) Dong bo tat ca phuong phap dang bat ve dung nguong cua ung dung (0.60).
--    min_threshold/max_threshold duoc giu nguyen de khong vi pham trigger.
UPDATE threshold_config
SET threshold_value = 0.6000,
    updated_at = NOW()
WHERE is_active = 1
  AND threshold_value <> 0.6000;

-- 3) Kiem tra lai: khong con dong nao lech 0.60.
SELECT config_id, method_name, threshold_value, is_active
FROM threshold_config
WHERE is_active = 1
ORDER BY config_id;

-- 4) (Tuy chon) Kiem tra cac ket qua cu bi lech threshold_passed.
--    Chi doc, khong sua du lieu lich su.
SELECT method_type,
       COUNT(*) AS total,
       SUM(CASE WHEN threshold_passed = 1 THEN 1 ELSE 0 END) AS passed,
       SUM(CASE WHEN threshold_passed = 0 THEN 1 ELSE 0 END) AS not_passed
FROM similarity_results
GROUP BY method_type;

-- Rollback mau (chi khi that su can):
-- UPDATE threshold_config SET threshold_value = 0.7500, updated_at = NOW()
-- WHERE is_active = 1 AND method_name IN ('TF-IDF','AST','FEATURE_BASED','COMPOSITE','OVERALL');
