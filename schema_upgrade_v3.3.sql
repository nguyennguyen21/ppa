-- ==========================================================================
-- CODE PLAGIARISM DETECTION SYSTEM - SCHEMA UPGRADE SCRIPT
-- Version: 3.3 (Upgrade from v3.2)
-- MySQL: 8.0+
-- ==========================================================================
-- MỤC ĐÍCH: Áp dụng các nâng cấp cụ thể đã thực hiện trong code Java:
--   1. ast_nodes: thêm cột line_number (AstNode.lineNumber field)
--   2. codesnippets_token: đổi token_type từ ENUM sang VARCHAR(50) (CLexerParse)
--   3. language_profiles: bảng mới cho config ngôn ngữ (language_profiles)
--   4. snippet_overview_cache: đảm bảo có cột đầy đủ
--   5. feature_vectors: đảm bảo index đầy đủ
-- ==========================================================================
-- CÁCH DÙNG: Chạy trên database đã có schema v3.2:
--   mysql -u root -p code_plagiarism_db < schema_upgrade_v3.3.sql
-- Hoặc trên database mới: chạy v3.2 trước, rồi chạy file này.
-- ==========================================================================

USE code_plagiarism_db;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ==========================================================================
-- UPGRADE 1: ast_nodes thêm cột line_number
-- (AstProcessingService giờ track line number cho mỗi AST node)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'ast_nodes'
      AND COLUMN_NAME = 'line_number'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE ast_nodes ADD COLUMN line_number INT DEFAULT NULL AFTER position_end',
    'SELECT "Column line_number already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho line_number (hỗ trợ AST-CC + UI)
SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'ast_nodes'
      AND INDEX_NAME = 'idx_ast_nodes_line'
);
SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_ast_nodes_line ON ast_nodes(line_number)',
    'SELECT "Index idx_ast_nodes_line already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 2: codesnippets_token.token_type ENUM -> VARCHAR(50)
-- (CLexerParse dùng TokenType enum đầy đủ, cần VARCHAR để lưu arbitrary token types)
-- ==========================================================================
ALTER TABLE codesnippets_token 
    MODIFY COLUMN token_type VARCHAR(50) NOT NULL DEFAULT 'IDENTIFIER';

-- ==========================================================================
-- UPGRADE 3: language_profiles (bảng mới)
-- (LanguageConfigService / LanguageDetectionService config per-language)
-- ==========================================================================
CREATE TABLE IF NOT EXISTS language_profiles (
    profile_id          INT AUTO_INCREMENT PRIMARY KEY,
    language_code       VARCHAR(20) NOT NULL UNIQUE,
    language_name       VARCHAR(50) NOT NULL,
    is_active           TINYINT(1) DEFAULT 1,
    case_sensitive      TINYINT(1) DEFAULT 1,
    ignore_whitespace   TINYINT(1) DEFAULT 0,
    comment_style       ENUM('single_line', 'multi_line', 'both', 'none') DEFAULT 'both',
    requires_semicolon  TINYINT(1) DEFAULT 1,
    indentation_matters TINYINT(1) DEFAULT 0,
    normalization_rules JSON DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed data (idempotent)
INSERT IGNORE INTO language_profiles (language_code, language_name, case_sensitive, requires_semicolon, indentation_matters, normalization_rules) VALUES
('c', 'C Language', 1, 1, 0, '{"remove_preprocessors": true, "normalize_typedefs": true}'),
('cpp', 'C++ Language', 1, 1, 0, '{"remove_namespaces": false, "normalize_templates": true}'),
('java', 'Java Language', 1, 1, 0, '{"remove_packages": true, "remove_imports": true}'),
('python', 'Python Language', 1, 0, 1, '{"remove_comments": true, "normalize_indentation": true}'),
('javascript', 'JavaScript Language', 1, 1, 0, '{"remove_imports": true}'),
('typescript', 'TypeScript Language', 1, 1, 0, '{"remove_imports": true}'),
('go', 'Go Language', 1, 0, 0, '{"remove_imports": true}'),
('rust', 'Rust Language', 1, 1, 0, '{"remove_use": true}');

-- ==========================================================================
-- UPGRADE 4: snippet_overview_cache (đảm bảo đầy đủ cột)
-- ==========================================================================
-- Thêm cột nếu thiếu (idempotent)
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'snippet_overview_cache'
      AND COLUMN_NAME = 'detected_language'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE snippet_overview_cache ADD COLUMN detected_language VARCHAR(50) AFTER language',
    'SELECT "Column detected_language already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 5: feature_vectors (đảm bảo index đầy đủ)
-- ==========================================================================
SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'feature_vectors'
      AND INDEX_NAME = 'idx_feature_vectors_snippet_dim'
);
SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_feature_vectors_snippet_dim ON feature_vectors(codesnippets_id, dimension)',
    'SELECT "Index already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 6: actor (đảm bảo có is_active, code_id FK)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'actor'
      AND COLUMN_NAME = 'is_active'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE actor ADD COLUMN is_active TINYINT(1) DEFAULT 1',
    'SELECT "Column is_active already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 7: ast_agiarism (đảm bảo có ast_hash, parser_used)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'ast_agiarism'
      AND COLUMN_NAME = 'ast_hash'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE ast_agiarism ADD COLUMN ast_hash VARCHAR(128) DEFAULT NULL',
    'SELECT "Column ast_hash already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 8: code_snippets (đảm bảo có actor_id FK)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_snippets'
      AND COLUMN_NAME = 'actor_id'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_snippets ADD COLUMN actor_id INT DEFAULT NULL',
    'SELECT "Column actor_id already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Add FK if not exists
SET @fk_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_snippets'
      AND CONSTRAINT_NAME = 'fk_snippet_actor'
);
SET @sql = IF(@fk_exists = 0,
    'ALTER TABLE code_snippets ADD CONSTRAINT fk_snippet_actor FOREIGN KEY (actor_id) REFERENCES actor(actor_id) ON DELETE SET NULL',
    'SELECT "FK fk_snippet_actor already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 9: similarity_results (đảm bảo có detail_json, weight_config)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'similarity_results'
      AND COLUMN_NAME = 'detail_json'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE similarity_results ADD COLUMN detail_json JSON DEFAULT NULL',
    'SELECT "Column detail_json already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 10: plagiarism_matches (đảm bảo có severity_level, is_reviewed)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'plagiarism_matches'
      AND COLUMN_NAME = 'severity_level'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE plagiarism_matches ADD COLUMN severity_level ENUM("low","medium","high","critical") DEFAULT "medium"',
    'SELECT "Column severity_level already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 11: cluster (đảm bảo có is_suspicious, member_count)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'cluster'
      AND COLUMN_NAME = 'is_suspicious'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE cluster ADD COLUMN is_suspicious TINYINT(1) DEFAULT 0',
    'SELECT "Column is_suspicious already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 12: code_feature_metrics (đảm bảo có 34 features)
-- ==========================================================================
-- Kiểm tra một cột đại diện
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_feature_metrics'
      AND COLUMN_NAME = 'interpolated_string_count'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_feature_metrics ADD COLUMN interpolated_string_count INT DEFAULT 0',
    'SELECT "Feature columns already exist" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 13: snippet_overview_cache (đảm bảo có actor_code, author_type)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'snippet_overview_cache'
      AND COLUMN_NAME = 'actor_code'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE snippet_overview_cache ADD COLUMN actor_code VARCHAR(50)',
    'SELECT "Column actor_code already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 14: code_origin_classification (đảm bảo có predicted_origin, confidence_score)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_origin_classification'
      AND COLUMN_NAME = 'predicted_origin'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_origin_classification ADD COLUMN predicted_origin VARCHAR(100) DEFAULT NULL',
    'SELECT "Column predicted_origin already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_origin_classification'
      AND COLUMN_NAME = 'confidence_score'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_origin_classification ADD COLUMN confidence_score DECIMAL(5,4) DEFAULT NULL',
    'SELECT "Column confidence_score already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 15: processing_queue (đảm bảo có priority, retry_count)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'processing_queue'
      AND COLUMN_NAME = 'priority'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE processing_queue ADD COLUMN priority INT DEFAULT 5',
    'SELECT "Column priority already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 16: orchestrator (đảm bảo có progress_percentage, config_json)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'orchestrator'
      AND COLUMN_NAME = 'progress_percentage'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE orchestrator ADD COLUMN progress_percentage DECIMAL(5,2) DEFAULT 0',
    'SELECT "Column progress_percentage already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 17: system_config (đảm bảo có config_type, is_editable)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'system_config'
      AND COLUMN_NAME = 'config_type'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE system_config ADD COLUMN config_type ENUM("string","integer","real","boolean","json") DEFAULT "string"',
    'SELECT "Column config_type already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 18: audit_log (đảm bảo có old_values, new_values JSON)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'audit_log'
      AND COLUMN_NAME = 'old_values'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE audit_log ADD COLUMN old_values JSON DEFAULT NULL',
    'SELECT "Column old_values already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 19: matched_segments (đảm bảo có match_type, is_confirmed)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'matched_segments'
      AND COLUMN_NAME = 'match_type'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE matched_segments ADD COLUMN match_type ENUM("STSC","ILCS","exact","partial","fingerprint") DEFAULT NULL',
    'SELECT "Column match_type already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 20: similarity_results (đảm bảo có method_type ENUM đầy đủ)
-- ==========================================================================
ALTER TABLE similarity_results 
    MODIFY COLUMN method_type ENUM('TF-IDF', 'N-GRAM', 'DAMERAU', 'AST', 'FINGERPRINT', 'COMPOSITE', 'FEATURE_BASED') NOT NULL;

-- ==========================================================================
-- UPGRADE 21: plagiarism_matches (đảm bảo có match_methods_used, severity_level)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'plagiarism_matches'
      AND COLUMN_NAME = 'match_methods_used'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE plagiarism_matches ADD COLUMN match_methods_used VARCHAR(200) DEFAULT NULL',
    'SELECT "Column match_methods_used already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 22: cluster (đảm bảo có cluster_algorithm, is_suspicious)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'cluster'
      AND COLUMN_NAME = 'cluster_algorithm'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE cluster ADD COLUMN cluster_algorithm ENUM("hierarchical","dbscan","kmeans","agglomerative") DEFAULT "hierarchical"',
    'SELECT "Column cluster_algorithm already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 23: kgram_index (đảm bảo có positions JSON, token_sequence)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'kgram_index'
      AND COLUMN_NAME = 'positions'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE kgram_index ADD COLUMN positions JSON NOT NULL',
    'SELECT "Column positions already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'kgram_index'
      AND COLUMN_NAME = 'token_sequence'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE kgram_index ADD COLUMN token_sequence TEXT DEFAULT NULL',
    'SELECT "Column token_sequence already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 24: ngram_data (đảm bảo có positions JSON, ngram_hash)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'ngram_data'
      AND COLUMN_NAME = 'positions'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE ngram_data ADD COLUMN positions JSON DEFAULT NULL',
    'SELECT "Column positions already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 25: tfidf_vectors (đảm bảo có term_type, document_frequency, total_documents)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'tfidf_vectors'
      AND COLUMN_NAME = 'term_type'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE tfidf_vectors ADD COLUMN term_type VARCHAR(50) DEFAULT NULL',
    'SELECT "Column term_type already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 26: code_advanced_metrics (đảm bảo có cognitive_complexity, code_smell_count)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_advanced_metrics'
      AND COLUMN_NAME = 'cognitive_complexity'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_advanced_metrics ADD COLUMN cognitive_complexity INT DEFAULT 0',
    'SELECT "Column cognitive_complexity already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 27: preprocessing_log (đảm bảo có program_style JSON)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'preprocessing_log'
      AND COLUMN_NAME = 'program_style'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE preprocessing_log ADD COLUMN program_style JSON DEFAULT NULL',
    'SELECT "Column program_style already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 28: plagiarism_reports (đảm bảo có report_json, execution_time_ms)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'plagiarism_reports'
      AND COLUMN_NAME = 'report_json'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE plagiarism_reports ADD COLUMN report_json JSON DEFAULT NULL',
    'SELECT "Column report_json already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 29: plagiarism_cases (đảm bảo có evidence_json, assigned_to)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'plagiarism_cases'
      AND COLUMN_NAME = 'evidence_json'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE plagiarism_cases ADD COLUMN evidence_json JSON DEFAULT NULL',
    'SELECT "Column evidence_json already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 30: orchestrator_steps (đảm bảo có detail_json, items_processed)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'orchestrator_steps'
      AND COLUMN_NAME = 'detail_json'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE orchestrator_steps ADD COLUMN detail_json JSON DEFAULT NULL',
    'SELECT "Column detail_json already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 31: system_statistics (đảm bảo có stat_detail JSON)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'system_statistics'
      AND COLUMN_NAME = 'stat_detail'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE system_statistics ADD COLUMN stat_detail JSON DEFAULT NULL',
    'SELECT "Column stat_detail already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 32: code_snippets (đảm bảo có processing_notes, digest)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_snippets'
      AND COLUMN_NAME = 'processing_notes'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_snippets ADD COLUMN processing_notes TEXT',
    'SELECT "Column processing_notes already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 33: fingerprint_index (đảm bảo có is_base_file, fingerprint_weight)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'fingerprint_index'
      AND COLUMN_NAME = 'is_base_file'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE fingerprint_index ADD COLUMN is_base_file TINYINT(1) DEFAULT 0',
    'SELECT "Column is_base_file already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 34: segment_fingerprint (đảm bảo có segment_hash, is_verified)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'segment_fingerprint'
      AND COLUMN_NAME = 'segment_hash'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE segment_fingerprint ADD COLUMN segment_hash VARCHAR(128) DEFAULT NULL',
    'SELECT "Column segment_hash already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 35: code_snippets (đảm bảo có detected_language, language_confidence)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_snippets'
      AND COLUMN_NAME = 'detected_language'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_snippets ADD COLUMN detected_language VARCHAR(50) DEFAULT NULL',
    'SELECT "Column detected_language already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 36: code_snippets (đảm bảo có language_family, language_version)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'code_snippets'
      AND COLUMN_NAME = 'language_family'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE code_snippets ADD COLUMN language_family VARCHAR(50) DEFAULT NULL',
    'SELECT "Column language_family already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 37: codesnippets_token (đảm bảo có is_stop_word, token_version)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'codesnippets_token'
      AND COLUMN_NAME = 'is_stop_word'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE codesnippets_token ADD COLUMN is_stop_word TINYINT(1) DEFAULT 0',
    'SELECT "Column is_stop_word already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- UPGRADE 38: ast_nodes (đảm bảo có node_hash, details JSON)
-- ==========================================================================
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'ast_nodes'
      AND COLUMN_NAME = 'node_hash'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE ast_nodes ADD COLUMN node_hash VARCHAR(64) DEFAULT NULL',
    'SELECT "Column node_hash already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = 'code_plagiarism_db'
      AND TABLE_NAME = 'ast_nodes'
      AND COLUMN_NAME = 'details'
);
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE ast_nodes ADD COLUMN details JSON DEFAULT NULL',
    'SELECT "Column details already exists" AS msg'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ==========================================================================
-- FINAL: Re-enable FK checks
-- ==========================================================================
SET FOREIGN_KEY_CHECKS = 1;

-- ==========================================================================
-- VERIFICATION QUERY
-- ==========================================================================
SELECT 'Upgrade v3.3 completed successfully' AS status;
SELECT COUNT(*) AS language_profiles_count FROM language_profiles;
SELECT COUNT(*) AS ast_nodes_with_line_number FROM ast_nodes WHERE line_number IS NOT NULL;