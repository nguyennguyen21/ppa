-- ==========================================================================
-- CODE PLAGIARISM DETECTION SYSTEM - SCHEMA UPGRADE v4.1
-- Version: 4.1 (Normalization + Cleanup, builds on v4.0)
-- MySQL: 8.0+
-- ==========================================================================
-- MỤC ĐÍCH: Chuẩn hóa (3NF/BCNF) + Loại bỏ bảng thừa:
--   1. Tạo bảng 'kgram' (normalize kgram_hash → kgram_value, kgram_size) — fix BCNF
--   2. Tạo bảng 'language' (normalize language → language_family) — fix 3NF
--   3. Loại bỏ circular FK (giữ chỉ code_snippets.actor_id → actor)
--   4. Drop bảng thừa: feature_vectors, snippet_overview_cache
--   5. Migrate dữ liệu từ bảng cũ sang bảng mới
--   6. Thêm FK từ kgram_index → kgram, code_snippets → language
--   7. Seed data cho bảng language
-- ==========================================================================
-- CÁCH DÙNG: Chạy sau v4.0:
--   mysql -u root -p code_plagiarism_db < schema_upgrade_v4.1.sql
-- Idempotent: chạy nhiều lần không lỗi.
-- ==========================================================================

USE code_plagiarism_db;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ==========================================================================
-- UPGRADE A: Tạo bảng 'language' (normalize language → language_family)
-- ==========================================================================
CREATE TABLE IF NOT EXISTS language (
    language_code       VARCHAR(20) PRIMARY KEY,
    language_name       VARCHAR(50) NOT NULL,
    language_family     VARCHAR(50) DEFAULT NULL,
    is_active           TINYINT(1) DEFAULT 1,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed data (idempotent)
INSERT IGNORE INTO language (language_code, language_name, language_family) VALUES
('c', 'C', 'C/C++'),
('cpp', 'C++', 'C/C++'),
('java', 'Java', 'JVM'),
('python', 'Python', 'Python'),
('javascript', 'JavaScript', 'ECMAScript'),
('typescript', 'TypeScript', 'ECMAScript'),
('go', 'Go', 'Go'),
('rust', 'Rust', 'Rust'),
('csharp', 'C#', '.NET'),
('kotlin', 'Kotlin', 'JVM'),
('scala', 'Scala', 'JVM'),
('ruby', 'Ruby', 'Ruby'),
('php', 'PHP', 'PHP'),
('swift', 'Swift', 'Swift');

-- Note: code_snippets.language is NOT NULL, so ON DELETE SET NULL is not allowed.
-- We keep language as a reference column without FK constraint (lookup table pattern).
-- This avoids breaking the NOT NULL constraint while still normalizing via the language table.
-- If referential integrity is needed, change language to nullable first:
--   ALTER TABLE code_snippets MODIFY COLUMN language VARCHAR(50) DEFAULT NULL;

-- ==========================================================================
-- UPGRADE B: Tạo bảng 'kgram' (normalize kgram_hash → kgram_value, kgram_size)
-- ==========================================================================
CREATE TABLE IF NOT EXISTS kgram (
    kgram_hash          VARCHAR(128) PRIMARY KEY,
    kgram_value         TEXT DEFAULT NULL,
    kgram_size          INT NOT NULL DEFAULT 5,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

-- Migrate dữ liệu từ kgram_index sang kgram (idempotent)
INSERT IGNORE INTO kgram (kgram_hash, kgram_value, kgram_size)
SELECT DISTINCT kgram_hash, kgram_value, kgram_size
FROM kgram_index
WHERE kgram_hash IS NOT NULL;

-- Thêm FK từ kgram_index.kgram_hash → kgram.kgram_hash (nếu chưa có)
SET @fk_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'kgram_index'
      AND CONSTRAINT_NAME = 'fk_kgram_index_hash'
);
SET @sql = IF(@fk_exists = 0,
    'ALTER TABLE kgram_index ADD CONSTRAINT fk_kgram_index_hash FOREIGN KEY (kgram_hash) REFERENCES kgram(kgram_hash) ON DELETE CASCADE',
    'SELECT "FK fk_kgram_index_hash already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE C: Loại bỏ circular FK (giữ chỉ code_snippets.actor_id → actor)
-- ==========================================================================
-- Xóa TẤT CẢ FK trên actor.code_id (circular) — bao gồm cả Hibernate-generated FK
SET @fk_name = (
    SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'actor'
      AND COLUMN_NAME = 'code_id'
      AND REFERENCED_TABLE_NAME IS NOT NULL
    LIMIT 1
);
SET @sql = IF(@fk_name IS NOT NULL,
    CONCAT('ALTER TABLE actor DROP FOREIGN KEY ', @fk_name),
    'SELECT "No FK on actor.code_id" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Xóa cột actor.code_id (redundant, circular)
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'actor'
      AND COLUMN_NAME = 'code_id'
);
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE actor DROP COLUMN code_id',
    'SELECT "Column code_id already dropped" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE D: Drop bảng thừa (FeatureVector, SnippetOverviewCache)
-- ==========================================================================
-- feature_vectors: redundant với code_feature_metrics (cùng 34 features dạng cột)
-- snippet_overview_cache: redundant với view v_snippet_overview

-- Drop feature_vectors
DROP TABLE IF EXISTS feature_vectors;

-- Drop snippet_overview_cache
DROP TABLE IF EXISTS snippet_overview_cache;

-- Drop v_snippet_overview_fast (leftover table/view pointing to dropped cache)
DROP TABLE IF EXISTS v_snippet_overview_fast;
DROP VIEW IF EXISTS v_snippet_overview_fast;

-- Drop index idx_cache_overview_status, idx_cache_overview_actor (nếu tồn tại)
-- (đã drop cùng table)

-- ==========================================================================
-- UPGRADE E: Drop trigger/procedure liên quan đến snippet_overview_cache
-- ==========================================================================
DROP TRIGGER IF EXISTS trg_update_cache_on_snippet_change;
DROP PROCEDURE IF EXISTS sp_refresh_snippet_overview;

-- Cập nhật view v_snippet_overview_fast (nếu còn dùng)
DROP VIEW IF EXISTS v_snippet_overview_fast;

-- ==========================================================================
-- UPGRADE F: Thêm index cho bảng mới
-- ==========================================================================
-- Idempotent index creation (MySQL 8.0 doesn't support CREATE INDEX IF NOT EXISTS)
SET @idx_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_NAME = 'kgram' AND INDEX_NAME = 'idx_kgram_hash_size');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_kgram_hash_size ON kgram(kgram_hash, kgram_size)', 'SELECT "Index exists"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_NAME = 'language' AND INDEX_NAME = 'idx_language_family');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_language_family ON language(language_family)', 'SELECT "Index exists"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE G: Seed data cho bảng language (DML)
-- ==========================================================================
-- (Đã seed ở UPGRADE A, idempotent via INSERT IGNORE)

-- ==========================================================================
-- UPGRADE H: Cập nhật view v_snippet_overview (loại bỏ reference đến cache)
-- ==========================================================================
CREATE OR REPLACE VIEW v_snippet_overview AS
SELECT 
    cs.code_id, cs.language, cs.detected_language, cs.language_confidence, cs.student_name,
    cs.algorithm_name, cs.status, cs.inserted_at,
    a.actor_code, a.actor_type AS author_type,
    COUNT(DISTINCT ct.token_id) AS token_count,
    fm.function_count_feat, fm.loop_count_feat, fm.conditional_count,
    fm.cyclomatic_complexity_feat, fm.unique_identifier_count
FROM code_snippets cs
LEFT JOIN actor a ON cs.actor_id = a.actor_id
LEFT JOIN codesnippets_token ct ON cs.code_id = ct.codesnippets_id
LEFT JOIN code_feature_metrics fm ON cs.code_id = fm.codesnippets_id
GROUP BY cs.code_id, cs.language, cs.detected_language, cs.language_confidence, cs.student_name, 
         cs.algorithm_name, cs.status, cs.inserted_at, 
         a.actor_code, a.actor_type,
         fm.function_count_feat, fm.loop_count_feat, fm.conditional_count, fm.cyclomatic_complexity_feat, fm.unique_identifier_count;

-- ==========================================================================
-- UPGRADE E2: Drop report_id from cluster (plagiarism_reports dropped)
-- ==========================================================================
-- Drop any FK on cluster.report_id first
SET @fk_name = (
    SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'cluster'
      AND COLUMN_NAME = 'report_id'
      AND REFERENCED_TABLE_NAME IS NOT NULL
    LIMIT 1
);
SET @sql = IF(@fk_name IS NOT NULL,
    CONCAT('ALTER TABLE cluster DROP FOREIGN KEY ', @fk_name),
    'SELECT "No FK on cluster.report_id" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'cluster'
      AND COLUMN_NAME = 'report_id'
);
SET @sql = IF(@col_exists > 0,
    'ALTER TABLE cluster DROP COLUMN report_id',
    'SELECT "Column report_id already dropped" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE F2: Drop 13 dead tables (unused, no DB maintenance)
-- ==========================================================================
DROP TABLE IF EXISTS edit_distance;
DROP TABLE IF EXISTS feature_similarity;
DROP TABLE IF EXISTS feature_similarity_cache;
DROP TABLE IF EXISTS orchestrator_steps;
DROP TABLE IF EXISTS orchestrator;
DROP TABLE IF EXISTS plagiarism_cases;
DROP TABLE IF EXISTS plagiarism_reports;
DROP TABLE IF EXISTS preprocessing_log;
DROP TABLE IF EXISTS segment_fingerprint;
DROP TABLE IF EXISTS syntax_rules;
DROP TABLE IF EXISTS syntaxrule_group;
DROP TABLE IF EXISTS system_config;
DROP TABLE IF EXISTS threshold_config;

-- ==========================================================================
-- FINAL: Re-enable FK checks
-- ==========================================================================
SET FOREIGN_KEY_CHECKS = 1;

-- ==========================================================================
-- VERIFICATION
-- ==========================================================================
SELECT 'Upgrade v4.1 completed successfully' AS status;
SELECT COUNT(*) AS language_count FROM language;
SELECT COUNT(*) AS kgram_count FROM kgram;
SELECT COUNT(*) AS actor_columns FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_NAME = 'actor' AND COLUMN_NAME = 'code_id';
SELECT 'feature_vectors dropped' AS msg FROM (SELECT 1) t WHERE NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_NAME = 'feature_vectors');
SELECT 'snippet_overview_cache dropped' AS msg FROM (SELECT 1) t WHERE NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_NAME = 'snippet_overview_cache');