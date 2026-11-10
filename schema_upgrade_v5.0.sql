-- ============================================================================
--  PPA - Code Plagiarism Detection System
--  SCHEMA UPGRADE v5.0  (Normalization / integrity pass)
--  --------------------------------------------------------------------------
--  Muc tieu:
--    * 1NF : loai bo cot rac (luru_b0_c2_l6u), giai thich cac JSON index payload
--    * 3NF : loai bo phu thuoc bac cau (transitive dependency)
--              - code_snippets.language_family      -> language.language_family
--              - language_profiles.language_name    -> language.language_name
--              - language_profiles.is_active        -> language.is_active
--              - kgram_index.kgram_value            -> kgram.kgram_value
--              - kgram_index.kgram_size             -> kgram.kgram_size
--              - codesnippets_token.total_token_count-> COUNT(*) theo codesnippets_id
--    * BCNF: sau khi bo cac cot tren, moi bang chi con 1 candidate key
--    * Integrity: them FK code_snippets.language -> language.language_code
--                 them FK language_profiles.language_code -> language.language_code
--    * Cleanup: xoa cac object DB con tro toi bang da drop o v4.1
--              (v_feature_similarity_summary, v_processing_stats,
--               fn_check_threshold, sp_refresh_feature_similarity_cache, ev_refresh_cache)
--
--  Script nay IDEMPOTENT: chay lai nhieu lan khong loi.
--  Chay sau schema_upgrade_v4.1.sql.
-- ============================================================================

USE code_plagiarism_db;

SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================================
-- 0. Dam bao bang chuan hoa `language` co du du lieu truoc khi tao FK
-- ============================================================================
INSERT IGNORE INTO language (language_code, language_name, language_family, is_active)
SELECT DISTINCT s.language,
       CONCAT(UPPER(LEFT(s.language, 1)), SUBSTRING(s.language, 2)),
       NULL,
       1
FROM code_snippets s
WHERE s.language IS NOT NULL AND s.language <> '';

INSERT IGNORE INTO language (language_code, language_name, language_family, is_active)
SELECT DISTINCT p.language_code,
       CONCAT(UPPER(LEFT(p.language_code, 1)), SUBSTRING(p.language_code, 2)),
       NULL,
       1
FROM language_profiles p
WHERE p.language_code IS NOT NULL AND p.language_code <> '' AND p.language_code NOT IN (SELECT language_code FROM language);

-- ============================================================================
-- 1. code_snippets: drop cot rac + cot trung lap (3NF)
-- ============================================================================
SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='code_snippets'
                     AND COLUMN_NAME='luru_b0_c2_l6u');
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE code_snippets DROP COLUMN luru_b0_c2_l6u',
    'SELECT "code_snippets.luru_b0_c2_l6u already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='code_snippets'
                     AND COLUMN_NAME='language_family');
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE code_snippets DROP COLUMN language_family',
    'SELECT "code_snippets.language_family already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================================
-- 2. FK: code_snippets.language -> language.language_code
-- ============================================================================
SET @fk_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
                  WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='code_snippets'
                    AND CONSTRAINT_NAME='fk_snippet_language');
SET @sql = IF(@fk_exists = 0,
    'ALTER TABLE code_snippets ADD CONSTRAINT fk_snippet_language FOREIGN KEY (language) REFERENCES language(language_code) ON UPDATE CASCADE ON DELETE RESTRICT',
    'SELECT "FK fk_snippet_language already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================================
-- 3. language_profiles: bo cot trung lap voi language + FK
-- ============================================================================
SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='language_profiles'
                     AND COLUMN_NAME='language_name');
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE language_profiles DROP COLUMN language_name',
    'SELECT "language_profiles.language_name already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='language_profiles'
                     AND COLUMN_NAME='is_active');
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE language_profiles DROP COLUMN is_active',
    'SELECT "language_profiles.is_active already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @fk_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
                  WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='language_profiles'
                    AND CONSTRAINT_NAME='fk_profile_language');
SET @sql = IF(@fk_exists = 0,
    'ALTER TABLE language_profiles ADD CONSTRAINT fk_profile_language FOREIGN KEY (language_code) REFERENCES language(language_code) ON UPDATE CASCADE ON DELETE CASCADE',
    'SELECT "FK fk_profile_language already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================================
-- 4. kgram_index: bo cot trung lap voi bang chuan hoa `kgram` (3NF)
-- ============================================================================
SET @idx_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='kgram_index'
                     AND INDEX_NAME='idx_kgram_size');
SET @sql = IF(@idx_exists > 0,
    'ALTER TABLE kgram_index DROP INDEX idx_kgram_size',
    'SELECT "idx_kgram_size already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='kgram_index'
                     AND INDEX_NAME='idx_kgram_hash_size');
SET @sql = IF(@idx_exists > 0,
    'ALTER TABLE kgram_index DROP INDEX idx_kgram_hash_size',
    'SELECT "idx_kgram_hash_size already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='kgram_index'
                     AND COLUMN_NAME='kgram_value');
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE kgram_index DROP COLUMN kgram_value',
    'SELECT "kgram_index.kgram_value already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='kgram_index'
                     AND COLUMN_NAME='kgram_size');
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE kgram_index DROP COLUMN kgram_size',
    'SELECT "kgram_index.kgram_size already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='kgram_index'
                     AND INDEX_NAME='idx_kgram_hash_snippet');
SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_kgram_hash_snippet ON kgram_index (kgram_hash, codesnippets_id)',
    'SELECT "idx_kgram_hash_snippet already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Index ho tro join kgram_index -> kgram theo kich thuoc k-gram
SET @idx_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='kgram'
                     AND INDEX_NAME='idx_kgram_size_lookup');
SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_kgram_size_lookup ON kgram (kgram_size)',
    'SELECT "idx_kgram_size_lookup already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================================
-- 5. codesnippets_token: bo cot tong hop lap lai (transitive dependency)
-- ============================================================================
SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='codesnippets_token'
                     AND COLUMN_NAME='total_token_count');
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE codesnippets_token DROP COLUMN total_token_count',
    'SELECT "codesnippets_token.total_token_count already dropped" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================================
-- 6. Cleanup: cac object con tro toi bang da drop o v4.1
-- ============================================================================
DROP VIEW IF EXISTS v_feature_similarity_summary;   -- tro toi feature_similarity (dropped)
DROP VIEW IF EXISTS v_processing_stats;             -- tro toi orchestrator (dropped)
DROP TABLE IF EXISTS v_snippet_overview_fast;       -- bang cache vat ly con sot lai (Hibernate tung tao lai)
DROP FUNCTION IF EXISTS fn_check_threshold;         -- tro toi threshold_config (dropped)
DROP PROCEDURE IF EXISTS sp_refresh_feature_similarity_cache; -- tro toi feature_similarity_cache (dropped)
DROP EVENT IF EXISTS ev_refresh_cache;              -- goi procedure da drop

-- ============================================================================
-- 7. Kiem tra ket qua
-- ============================================================================
SELECT 'code_snippets columns' AS check_name, COUNT(*) AS value
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='code_snippets'
  AND COLUMN_NAME IN ('luru_b0_c2_l6u','language_family')
UNION ALL
SELECT 'language_profiles duplicated columns', COUNT(*)
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='language_profiles'
  AND COLUMN_NAME IN ('language_name','is_active')
UNION ALL
SELECT 'kgram_index duplicated columns', COUNT(*)
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='kgram_index'
  AND COLUMN_NAME IN ('kgram_value','kgram_size')
UNION ALL
SELECT 'codesnippets_token.total_token_count', COUNT(*)
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_NAME='codesnippets_token'
  AND COLUMN_NAME='total_token_count'
UNION ALL
SELECT 'broken views remaining', COUNT(*)
FROM INFORMATION_SCHEMA.VIEWS
WHERE TABLE_SCHEMA='code_plagiarism_db'
  AND TABLE_NAME IN ('v_feature_similarity_summary','v_processing_stats')
UNION ALL
SELECT 'base tables', COUNT(*)
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_SCHEMA='code_plagiarism_db' AND TABLE_TYPE='BASE TABLE';

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
--  KHÔI PHUC threshold_config (fix bug v5.1)
--  2 trigger trg_validate_threshold / trg_validate_threshold_update tren
--  similarity_results doc nguong tu bang nay; bang bi drop o v4.1 lam break
--  INSERT similarity_results ("Table 'code_plagiarism_db.threshold_config'
--  doesn't exist"). Dinh nghia giu nguyen tu schema_complete_v4.0.sql.
--  Idempotent: CREATE IF NOT EXISTS + INSERT IGNORE.
-- ============================================================================
CREATE TABLE IF NOT EXISTS threshold_config (
    config_id           INT AUTO_INCREMENT PRIMARY KEY,
    method_name         ENUM('TF-IDF', 'N-GRAM', 'DAMERAU', 'AST', 'FINGERPRINT', 'COMPOSITE', 'FEATURE_BASED', 'OVERALL') NOT NULL UNIQUE,
    threshold_value     DECIMAL(5,4) NOT NULL,
    min_threshold       DECIMAL(5,4) DEFAULT NULL,
    max_threshold       DECIMAL(5,4) DEFAULT NULL,
    is_active           TINYINT(1) DEFAULT 1,
    description         TEXT,
    created_by          INT DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_threshold_value CHECK (threshold_value >= 0 AND threshold_value <= 1),
    FOREIGN KEY (created_by) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

INSERT IGNORE INTO threshold_config (method_name, threshold_value, min_threshold, max_threshold, description) VALUES
('TF-IDF',        0.75, 0.5, 0.95, 'Ngưỡng TF-IDF'),
('N-GRAM',        0.70, 0.5, 0.95, 'Ngưỡng N-gram'),
('DAMERAU',       0.80, 0.6, 0.95, 'Ngưỡng Damerau-Levenshtein'),
('AST',           0.75, 0.5, 0.95, 'Ngưỡng AST'),
('FINGERPRINT',   0.70, 0.5, 0.95, 'Ngưỡng fingerprint'),
('FEATURE_BASED', 0.75, 0.5, 0.95, 'Ngưỡng feature-based similarity'),
('COMPOSITE',     0.75, 0.5, 0.95, 'Ngưỡng tổng hợp'),
('OVERALL',       0.75, 0.5, 0.95, 'Ngưỡng tổng thể');

-- ============================================================================
--  PHAN BO SUNG. DML - DU LIEU THAM CHIEU
--  Bo sung profile cho cac ngon ngu con lai trong danh muc `language`
--  (dam bao LanguageConfigService luon tim thay cau hinh cho moi ngon ngu).
--  Idempotent: chay lai nhieu lan khong tao ban ghi trung.
-- ============================================================================
INSERT INTO `language_profiles`
    (`profile_id`, `language_code`, `case_sensitive`, `ignore_whitespace`, `comment_style`,
     `requires_semicolon`, `indentation_matters`, `normalization_rules`, `created_at`, `updated_at`)
VALUES
    (9,  'csharp',     1, 0, 'both', 1, 0, '{"remove_usings": true, "normalize_namespaces": true}', NOW(), NOW()),
    (10, 'kotlin',     1, 0, 'both', 1, 0, '{"remove_imports": true}', NOW(), NOW()),
    (11, 'php',        1, 0, 'both', 1, 0, '{"remove_tags": true, "remove_includes": true}', NOW(), NOW()),
    (12, 'ruby',       1, 0, 'both', 0, 0, '{"remove_require": true}', NOW(), NOW()),
    (13, 'scala',      1, 0, 'both', 1, 0, '{"remove_imports": true}', NOW(), NOW()),
    (14, 'swift',      1, 0, 'both', 1, 0, '{"remove_imports": true}', NOW(), NOW())
ON DUPLICATE KEY UPDATE `language_code` = VALUES(`language_code`);
