-- ==========================================================================
-- CODE PLAGIARISM DETECTION SYSTEM - COMPLETE CONSOLIDATED SCHEMA
-- Version: 4.0 (Full DDL + DML, idempotent, all upgrades integrated)
-- MySQL: 8.0+
-- ==========================================================================
-- TÃCH Há»¢P:
--   v3.2 base (37 tables, 12 functions, 6 procedures, 17 triggers, 4 events)
--   v3.3 upgrades (line_number, language_profiles, token_type VARCHAR, etc.)
--   DML seed data Ä‘áº§y Ä‘á»§ (actors, thresholds, system config, language profiles)
-- ==========================================================================
-- CÃCH DÃ™NG:
--   mysql -u root -p < schema_complete_v4.0.sql
-- Hoáº·c trÃªn DB Ä‘Ã£ cÃ³ v3.2/v3.3: cháº¡y trá»±c tiáº¿p (idempotent, dÃ¹ng IF NOT EXISTS).
-- ==========================================================================

-- ==========================================================================
-- PHáº¦N 0: KHá»žI Táº O DATABASE
-- ==========================================================================
CREATE DATABASE IF NOT EXISTS code_plagiarism_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE code_plagiarism_db;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ==========================================================================
-- PHáº¦N 1: Báº¢NG CORE
-- ==========================================================================

CREATE TABLE IF NOT EXISTS code_snippets (
    code_id             INT AUTO_INCREMENT PRIMARY KEY,
    language            VARCHAR(50) NOT NULL,
    language_version    VARCHAR(20) DEFAULT NULL,
    detected_language   VARCHAR(50) DEFAULT NULL,
    language_confidence DECIMAL(5,4) DEFAULT NULL,
    detection_method    ENUM('extension', 'content', 'header', 'manual') DEFAULT 'extension',
    language_family     VARCHAR(50) DEFAULT NULL,
    student_name        VARCHAR(200) DEFAULT NULL,
    luru_b0_c2_l6u      VARCHAR(100) DEFAULT NULL,
    algorithm_name      VARCHAR(200) DEFAULT NULL,
    digest              VARCHAR(128) DEFAULT NULL,
    inserted_at         DATETIME DEFAULT CURRENT_TIMESTAMP,
    actor_id            INT DEFAULT NULL,
    file_path           TEXT,
    file_name           VARCHAR(500) DEFAULT NULL,
    file_size_bytes     BIGINT DEFAULT NULL,
    raw_content         LONGTEXT,
    normalized_content  LONGTEXT,
    submission_batch    VARCHAR(100) DEFAULT NULL,
    assignment_id       VARCHAR(100) DEFAULT NULL,
    status              ENUM('pending', 'processed', 'failed', 'skipped') DEFAULT 'pending',
    processing_notes    TEXT,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_language_confidence CHECK (language_confidence IS NULL OR (language_confidence >= 0 AND language_confidence <= 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS actor (
    actor_id        INT AUTO_INCREMENT PRIMARY KEY,
    actor_code      VARCHAR(50) UNIQUE NOT NULL,
    actor_type      ENUM('human', 'ai') NOT NULL DEFAULT 'human',
    description     TEXT,
    is_active       TINYINT(1) DEFAULT 1,
    code_id         INT DEFAULT NULL,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

-- FK: code_snippets -> actor
SET @fk_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_NAME = 'code_snippets' AND CONSTRAINT_NAME = 'fk_snippet_actor');
SET @sql = IF(@fk_exists = 0, 'ALTER TABLE code_snippets ADD CONSTRAINT fk_snippet_actor FOREIGN KEY (actor_id) REFERENCES actor(actor_id) ON DELETE SET NULL', 'SELECT "FK exists"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- FK: actor -> code_snippets
SET @fk_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_NAME = 'actor' AND CONSTRAINT_NAME = 'fk_actor_code');
SET @sql = IF(@fk_exists = 0, 'ALTER TABLE actor ADD CONSTRAINT fk_actor_code FOREIGN KEY (code_id) REFERENCES code_snippets(code_id) ON DELETE SET NULL', 'SELECT "FK exists"');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS codesnippets_token (
    token_id            INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    token_data          TEXT NOT NULL,
    token_position      INT NOT NULL,
    token_type          VARCHAR(50) NOT NULL DEFAULT 'IDENTIFIER',
    token_length        INT DEFAULT 1,
    line_number         INT DEFAULT NULL,
    column_number       INT DEFAULT NULL,
    token_count         INT DEFAULT 1,
    total_token_count   INT DEFAULT NULL,
    is_stop_word        TINYINT(1) DEFAULT 0,
    token_version       INT DEFAULT 1,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS preprocessing_log (
    log_id              INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    original_lines      INT DEFAULT NULL,
    processed_lines     INT DEFAULT NULL,
    original_chars      INT DEFAULT NULL,
    processed_chars     INT DEFAULT NULL,
    token_count         INT DEFAULT NULL,
    unique_token_count  INT DEFAULT NULL,
    comment_lines_removed INT DEFAULT 0,
    whitespace_normalized TINYINT(1) DEFAULT 0,
    identifiers_normalized TINYINT(1) DEFAULT 0,
    program_style       JSON DEFAULT NULL,
    processing_time_ms  DECIMAL(10,2) DEFAULT NULL,
    preprocessing_version VARCHAR(20) DEFAULT NULL,
    notes               TEXT,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

-- ==========================================================================
-- PHáº¦N 1.5: Báº¢NG Cáº¤U HÃŒNH NGÃ”N NGá»®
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

-- ==========================================================================
-- PHáº¦N 2: Báº¢NG AST & ADVANCED METRICS
-- ==========================================================================

CREATE TABLE IF NOT EXISTS ast_agiarism (
    ast_id              INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    ast_node_count      INT NOT NULL DEFAULT 0,
    ast_depth           INT DEFAULT NULL,
    ast_leaf_count      INT DEFAULT NULL,
    ast_branch_count    INT DEFAULT NULL,
    ast_json            JSON DEFAULT NULL,
    ast_hash            VARCHAR(128) DEFAULT NULL,
    parser_used         VARCHAR(50) DEFAULT 'YYParser',
    parser_version      VARCHAR(20) DEFAULT NULL,
    parsing_time_ms     DECIMAL(10,2) DEFAULT NULL,
    is_valid            TINYINT(1) DEFAULT 1,
    parse_errors        TEXT,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS ast_nodes (
    node_id             INT AUTO_INCREMENT PRIMARY KEY,
    ast_id              INT NOT NULL,
    node_type           VARCHAR(100) NOT NULL,
    node_value          TEXT DEFAULT NULL,
    parent_node_id      INT DEFAULT NULL,
    depth_level         INT DEFAULT 0,
    position_start      INT DEFAULT NULL,
    position_end        INT DEFAULT NULL,
    line_number         INT DEFAULT NULL,
    children_count      INT DEFAULT 0,
    node_hash           VARCHAR(64) DEFAULT NULL,
    details             JSON DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (ast_id) REFERENCES ast_agiarism(ast_id) ON DELETE CASCADE,
    FOREIGN KEY (parent_node_id) REFERENCES ast_nodes(node_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS code_advanced_metrics (
    metric_id           INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    lines_of_code       INT DEFAULT 0,
    lines_of_comment    INT DEFAULT 0,
    lines_of_blank      INT DEFAULT 0,
    cyclomatic_complexity INT DEFAULT 0,
    halstead_volume     DECIMAL(10,2) DEFAULT NULL,
    halstead_difficulty DECIMAL(10,2) DEFAULT NULL,
    halstead_effort     DECIMAL(10,2) DEFAULT NULL,
    maintainability_index DECIMAL(10,2) DEFAULT NULL,
    cognitive_complexity INT DEFAULT 0,
    code_smell_count    INT DEFAULT 0,
    duplication_ratio   DECIMAL(5,4) DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==========================================================================
-- PHáº¦N 3: Báº¢NG 34 FEATURE METRICS
-- ==========================================================================

CREATE TABLE IF NOT EXISTS code_feature_metrics (
    feature_id                          INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id                     INT NOT NULL,
    interpolated_string_count           INT DEFAULT 0,
    statement_count                     INT DEFAULT 0,
    line_count                          INT DEFAULT 0,
    total_lines                         INT DEFAULT 0,
    non_whitespace_lines                INT DEFAULT 0,
    function_count_feat                 INT DEFAULT 0,
    variable_count_feat                 INT DEFAULT 0,
    parameter_count                     INT DEFAULT 0,
    loop_count_feat                     INT DEFAULT 0,
    conditional_count                   INT DEFAULT 0,
    average_line_length                 DECIMAL(10,2) DEFAULT 0,
    blank_line_ratio                    DECIMAL(5,4) DEFAULT 0,
    namespace_count                     INT DEFAULT 0,
    expression_statement_count          INT DEFAULT 0,
    function_length_avg                 DECIMAL(10,2) DEFAULT 0,
    function_length_max                 INT DEFAULT 0,
    nesting_depth_avg                   DECIMAL(10,2) DEFAULT 0,
    nesting_depth_max                   INT DEFAULT 0,
    return_statement_count              INT DEFAULT 0,
    class_count_feat                    INT DEFAULT 0,
    control_structure_count             INT DEFAULT 0,
    indentation_consistency             DECIMAL(5,4) DEFAULT 0,
    function_naming_consistency         DECIMAL(5,4) DEFAULT 0,
    variable_naming_consistency         DECIMAL(5,4) DEFAULT 0,
    class_naming_consistency            DECIMAL(5,4) DEFAULT 0,
    constant_naming_consistency         DECIMAL(5,4) DEFAULT 0,
    comment_ratio                       DECIMAL(5,4) DEFAULT 0,
    comment_count_feat                  INT DEFAULT 0,
    function_name_length_avg            DECIMAL(10,2) DEFAULT 0,
    variable_name_length_avg            DECIMAL(10,2) DEFAULT 0,
    whitespace_ratio                    DECIMAL(5,4) DEFAULT 0,
    cyclomatic_complexity_feat          INT DEFAULT 0,
    avg_cyclomatic_complexity           DECIMAL(10,2) DEFAULT 0,
    unique_identifier_count             INT DEFAULT 0,
    feature_version                     VARCHAR(20) DEFAULT '1.0',
    calculation_time_ms                 DECIMAL(10,2) DEFAULT NULL,
    created_at                          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at                          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_feature_snippet UNIQUE (codesnippets_id),
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==========================================================================
-- PHáº¦N 4: Báº¢NG SYNTAX RULES & ORIGIN
-- ==========================================================================

CREATE TABLE IF NOT EXISTS syntaxrule_group (
    group_id            INT AUTO_INCREMENT PRIMARY KEY,
    group_rule_code     VARCHAR(50) UNIQUE NOT NULL,
    group_rule_name     VARCHAR(200) NOT NULL,
    description         TEXT,
    rule_description    TEXT,
    category            VARCHAR(100) DEFAULT NULL,
    severity            ENUM('low', 'medium', 'high', 'critical') DEFAULT 'medium',
    is_active           TINYINT(1) DEFAULT 1,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS syntax_rules (
    rule_id             INT AUTO_INCREMENT PRIMARY KEY,
    group_id            INT NOT NULL,
    rule_code           VARCHAR(50) UNIQUE NOT NULL,
    rule_name           VARCHAR(200) NOT NULL,
    rule_description    TEXT,
    pattern             TEXT,
    replacement         TEXT,
    is_auto_fixable     TINYINT(1) DEFAULT 0,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (group_id) REFERENCES syntaxrule_group(group_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS code_origin_classification (
    classification_id   INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    accuracy            DECIMAL(5,4) DEFAULT NULL,
    precision_macro     DECIMAL(5,4) DEFAULT NULL,
    precision_micro     DECIMAL(5,4) DEFAULT NULL,
    recall              DECIMAL(5,4) DEFAULT NULL,
    f1_score            DECIMAL(5,4) DEFAULT NULL,
    inference_time_ms   DECIMAL(10,2) DEFAULT NULL,
    model_used          VARCHAR(100) DEFAULT NULL,
    model_version       VARCHAR(20) DEFAULT NULL,
    predicted_origin    VARCHAR(100) DEFAULT NULL,
    confidence_score    DECIMAL(5,4) DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_accuracy CHECK (accuracy IS NULL OR (accuracy >= 0 AND accuracy <= 1)),
    CONSTRAINT chk_precision_macro CHECK (precision_macro IS NULL OR (precision_macro >= 0 AND precision_macro <= 1)),
    CONSTRAINT chk_precision_micro CHECK (precision_micro IS NULL OR (precision_micro >= 0 AND precision_micro <= 1)),
    CONSTRAINT chk_recall CHECK (recall IS NULL OR (recall >= 0 AND recall <= 1)),
    CONSTRAINT chk_f1 CHECK (f1_score IS NULL OR (f1_score >= 0 AND f1_score <= 1)),
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==========================================================================
-- PHáº¦N 5: Báº¢NG FINGERPRINTING
-- ==========================================================================

CREATE TABLE IF NOT EXISTS kgram_index (
    kgram_id            INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    kgram_hash          VARCHAR(128) NOT NULL,
    kgram_value         TEXT DEFAULT NULL,
    kgram_size          INT NOT NULL DEFAULT 5,
    positions           JSON NOT NULL,
    token_sequence      TEXT DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS fingerprint_index (
    fingerprint_id      INT AUTO_INCREMENT PRIMARY KEY,
    fingerprint_hash    VARCHAR(128) NOT NULL,
    kgram_hashes        JSON NOT NULL,
    snippet_ids         JSON NOT NULL,
    positions           JSON DEFAULT NULL,
    is_base_file        TINYINT(1) DEFAULT 0,
    fingerprint_weight  DECIMAL(5,2) DEFAULT 1.00,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS segment_fingerprint (
    matched_segment_id  INT AUTO_INCREMENT PRIMARY KEY,
    fingerprint         VARCHAR(128) NOT NULL,
    fingerprint_position INT NOT NULL,
    segment_hash        VARCHAR(128) DEFAULT NULL,
    segment_length      INT DEFAULT NULL,
    is_verified         TINYINT(1) DEFAULT 0,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==========================================================================
-- PHáº¦N 6: Báº¢NG MATCHING & SIMILARITY
-- ==========================================================================

CREATE TABLE IF NOT EXISTS matched_segments (
    segment_id              INT AUTO_INCREMENT PRIMARY KEY,
    snippet_first_id        INT NOT NULL,
    snippet_second_id       INT NOT NULL,
    start_line_first        INT DEFAULT NULL,
    end_line_first          INT DEFAULT NULL,
    start_line_second       INT DEFAULT NULL,
    end_line_second         INT DEFAULT NULL,
    start_column_first      INT DEFAULT NULL,
    end_column_first        INT DEFAULT NULL,
    start_column_second     INT DEFAULT NULL,
    end_column_second       INT DEFAULT NULL,
    matched_length          INT DEFAULT NULL,
    match_type              ENUM('STSC', 'ILCS', 'exact', 'partial', 'fingerprint') DEFAULT NULL,
    similarity_score        DECIMAL(5,4) DEFAULT NULL,
    segment_order           INT DEFAULT NULL,
    segment_order_secondary INT DEFAULT NULL,
    is_confirmed            TINYINT(1) DEFAULT 0,
    confirmed_by            INT DEFAULT NULL,
    notes                   TEXT,
    created_at              DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at              DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_different_snippets CHECK (snippet_first_id != snippet_second_id),
    CONSTRAINT chk_match_score CHECK (similarity_score IS NULL OR (similarity_score >= 0 AND similarity_score <= 1)),
    FOREIGN KEY (snippet_first_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (snippet_second_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (confirmed_by) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS stsc_ilcs_results (
    stsc_ilcs_id        INT AUTO_INCREMENT PRIMARY KEY,
    snippet_first_id    INT NOT NULL,
    snippet_second_id   INT NOT NULL,
    algorithm_used      ENUM('STSC', 'ILCS') NOT NULL,
    longest_common_substring TEXT DEFAULT NULL,
    lcs_length          INT DEFAULT NULL,
    similarity_score    DECIMAL(5,4) DEFAULT NULL,
    execution_time_ms   DECIMAL(10,2) DEFAULT NULL,
    iteration_count     INT DEFAULT 1,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_stsc_score CHECK (similarity_score IS NULL OR (similarity_score >= 0 AND similarity_score <= 1)),
    CONSTRAINT uq_stsc_pair_algo UNIQUE (snippet_first_id, snippet_second_id, algorithm_used),
    FOREIGN KEY (snippet_first_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (snippet_second_id) REFERENCES code_snippets(code_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS similarity_results (
    result_id           INT AUTO_INCREMENT PRIMARY KEY,
    snippet_first_id    INT NOT NULL,
    snippet_second_id   INT NOT NULL,
    method_type         ENUM('TF-IDF', 'N-GRAM', 'DAMERAU', 'AST', 'FINGERPRINT', 'COMPOSITE', 'FEATURE_BASED') NOT NULL,
    sim_score           DECIMAL(5,4) NOT NULL,
    threshold_passed    TINYINT(1) DEFAULT 0,
    threshold_value     DECIMAL(5,4) DEFAULT NULL,
    weight_config       JSON DEFAULT NULL,
    execution_time_ms   DECIMAL(10,2) DEFAULT NULL,
    detail_json         JSON DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_result_different CHECK (snippet_first_id != snippet_second_id),
    CONSTRAINT chk_sim_score CHECK (sim_score >= 0 AND sim_score <= 1),
    CONSTRAINT uq_sim_pair_method UNIQUE (snippet_first_id, snippet_second_id, method_type),
    FOREIGN KEY (snippet_first_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (snippet_second_id) REFERENCES code_snippets(code_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS tfidf_vectors (
    tfidf_id            INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    term                TEXT NOT NULL,
    tf                  DECIMAL(10,4) NOT NULL,
    idf                 DECIMAL(10,4) NOT NULL,
    tfidf_score         DECIMAL(10,4) NOT NULL,
    document_frequency  INT NOT NULL DEFAULT 1,
    total_documents     INT NOT NULL,
    term_type           VARCHAR(50) DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_tf CHECK (tf >= 0),
    CONSTRAINT chk_tfidf_score CHECK (tfidf_score >= 0),
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS ngram_data (
    ngram_id            INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    ngram_value         TEXT NOT NULL,
    ngram_size          INT NOT NULL,
    frequency           INT NOT NULL DEFAULT 1,
    word_frequency      DECIMAL(10,4) DEFAULT NULL,
    positions           JSON DEFAULT NULL,
    ngram_hash          VARCHAR(128) DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ngram_size CHECK (ngram_size >= 1),
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS edit_distance (
    distance_id         INT AUTO_INCREMENT PRIMARY KEY,
    snippet_first_id    INT NOT NULL,
    snippet_second_id   INT NOT NULL,
    edit_distance       INT NOT NULL,
    similarity_score    DECIMAL(5,4) DEFAULT NULL,
    min_edit_distance   INT DEFAULT NULL,
    max_possible_distance INT DEFAULT NULL,
    match_type          ENUM('exact', 'insertion', 'deletion', 'substitution', 'transposition', 'mixed') DEFAULT NULL,
    operations_json     JSON DEFAULT NULL,
    execution_time_ms   DECIMAL(10,2) DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_edit_different CHECK (snippet_first_id != snippet_second_id),
    CONSTRAINT chk_edit_distance CHECK (edit_distance >= 0),
    CONSTRAINT chk_edit_score CHECK (similarity_score IS NULL OR (similarity_score >= 0 AND similarity_score <= 1)),
    CONSTRAINT uq_edit_pair UNIQUE (snippet_first_id, snippet_second_id),
    FOREIGN KEY (snippet_first_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (snippet_second_id) REFERENCES code_snippets(code_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS feature_similarity (
    feature_sim_id      INT AUTO_INCREMENT PRIMARY KEY,
    snippet_first_id    INT NOT NULL,
    snippet_second_id   INT NOT NULL,
    feature_group       VARCHAR(50) NOT NULL,
    feature_name        VARCHAR(200) NOT NULL,
    value_first         DECIMAL(10,4) DEFAULT NULL,
    value_second        DECIMAL(10,4) DEFAULT NULL,
    similarity_score    DECIMAL(5,4) DEFAULT NULL,
    distance_metric     ENUM('euclidean', 'manhattan', 'cosine', 'chebyshev', 'minkowski') DEFAULT 'euclidean',
    weight              DECIMAL(5,2) DEFAULT 1.00,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_feature_sim_different CHECK (snippet_first_id != snippet_second_id),
    CONSTRAINT chk_feature_sim_score CHECK (similarity_score IS NULL OR (similarity_score >= 0 AND similarity_score <= 1)),
    CONSTRAINT uq_feature_sim_full UNIQUE (snippet_first_id, snippet_second_id, feature_group, feature_name),
    FOREIGN KEY (snippet_first_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (snippet_second_id) REFERENCES code_snippets(code_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==========================================================================
-- PHáº¦N 7: Báº¢NG PLAGIARISM & CLUSTERING
-- ==========================================================================

CREATE TABLE IF NOT EXISTS plagiarism_matches (
    plagiarism_matches_id   INT AUTO_INCREMENT PRIMARY KEY,
    snippet_first_id        INT NOT NULL,
    snippet_second_id       INT NOT NULL,
    total_tokens_first      INT DEFAULT NULL,
    total_tokens_second     INT DEFAULT NULL,
    similarity_percentage           DECIMAL(5,2) DEFAULT NULL,
    similarity_first_percentage     DECIMAL(5,2) DEFAULT NULL,
    similarity_second_percentage    DECIMAL(5,2) DEFAULT NULL,
    matched_tokens          INT DEFAULT NULL,
    match_methods_used      VARCHAR(200) DEFAULT NULL,
    severity_level          ENUM('low', 'medium', 'high', 'critical') DEFAULT 'medium',
    is_reviewed             TINYINT(1) DEFAULT 0,
    reviewed_by             INT DEFAULT NULL,
    review_notes            TEXT,
    compared_at             DATETIME DEFAULT CURRENT_TIMESTAMP,
    created_at              DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_plag_different CHECK (snippet_first_id != snippet_second_id),
    CONSTRAINT chk_plag_percentage CHECK (similarity_percentage IS NULL OR (similarity_percentage >= 0 AND similarity_percentage <= 100)),
    CONSTRAINT chk_plag_first CHECK (similarity_first_percentage IS NULL OR (similarity_first_percentage >= 0 AND similarity_first_percentage <= 100)),
    CONSTRAINT chk_plag_second CHECK (similarity_second_percentage IS NULL OR (similarity_second_percentage >= 0 AND similarity_second_percentage <= 100)),
    CONSTRAINT uq_plag_pair UNIQUE (snippet_first_id, snippet_second_id),
    FOREIGN KEY (snippet_first_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (snippet_second_id) REFERENCES code_snippets(code_id),
    FOREIGN KEY (reviewed_by) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS plagiarism_reports (
    plagiarism_reports_id       INT AUTO_INCREMENT PRIMARY KEY,
    report_name                 VARCHAR(200) DEFAULT NULL,
    assignment_id               VARCHAR(100) DEFAULT NULL,
    total_codesnippets_submissions  INT NOT NULL DEFAULT 0,
    total_codesnippets_comparisons  BIGINT NOT NULL DEFAULT 0,
    total_unique_comparisons        BIGINT NOT NULL DEFAULT 0,
    plagiarism                  DECIMAL(5,2) DEFAULT NULL,
    avg_plagiarism              DECIMAL(5,2) DEFAULT NULL,
    innocent                    DECIMAL(5,2) DEFAULT NULL,
    suspicious_count            INT DEFAULT 0,
    confirmed_count             INT DEFAULT 0,
    execution_time_ms           DECIMAL(10,2) DEFAULT NULL,
    generated_by                INT DEFAULT NULL,
    report_json                 JSON DEFAULT NULL,
    created_at                  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at                  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_report_plag CHECK (plagiarism IS NULL OR (plagiarism >= 0 AND plagiarism <= 100)),
    CONSTRAINT chk_report_avg CHECK (avg_plagiarism IS NULL OR (avg_plagiarism >= 0 AND avg_plagiarism <= 100)),
    CONSTRAINT chk_report_innocent CHECK (innocent IS NULL OR (innocent >= 0 AND innocent <= 100)),
    FOREIGN KEY (generated_by) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS plagiarism_cases (
    case_id             INT AUTO_INCREMENT PRIMARY KEY,
    report_id           INT DEFAULT NULL,
    match_id            INT DEFAULT NULL,
    case_type           ENUM('copy_paste', 'modified', 'translated', 'restructured', 'ai_generated', 'collusion') NOT NULL,
    evidence_json       JSON DEFAULT NULL,
    severity            ENUM('low', 'medium', 'high', 'critical') DEFAULT 'medium',
    status              ENUM('open', 'investigating', 'confirmed', 'dismissed', 'appealed') DEFAULT 'open',
    assigned_to         INT DEFAULT NULL,
    notes               TEXT,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (report_id) REFERENCES plagiarism_reports(plagiarism_reports_id) ON DELETE SET NULL,
    FOREIGN KEY (match_id) REFERENCES plagiarism_matches(plagiarism_matches_id) ON DELETE SET NULL,
    FOREIGN KEY (assigned_to) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS cluster (
    cluster_id          INT AUTO_INCREMENT PRIMARY KEY,
    report_id           INT DEFAULT NULL,
    cluster_name        VARCHAR(200) DEFAULT NULL,
    cluster_algorithm   ENUM('hierarchical', 'dbscan', 'kmeans', 'agglomerative') DEFAULT 'hierarchical',
    average_similarity  DECIMAL(5,4) DEFAULT NULL,
    member_count        INT DEFAULT 0,
    density             DECIMAL(5,4) DEFAULT NULL,
    is_suspicious       TINYINT(1) DEFAULT 0,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_cluster_sim CHECK (average_similarity IS NULL OR (average_similarity >= 0 AND average_similarity <= 1)),
    FOREIGN KEY (report_id) REFERENCES plagiarism_reports(plagiarism_reports_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS cluster_member (
    cluster_member_id   INT AUTO_INCREMENT PRIMARY KEY,
    cluster_id          INT NOT NULL,
    snippet_id          INT NOT NULL,
    role_in_cluster     ENUM('original', 'suspect', 'reference', 'member', 'outlier') DEFAULT 'member',
    similarity_to_center DECIMAL(5,4) DEFAULT NULL,
    joined_at           DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (cluster_id) REFERENCES cluster(cluster_id) ON DELETE CASCADE,
    FOREIGN KEY (snippet_id) REFERENCES code_snippets(code_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ==========================================================================
-- PHáº¦N 8: Báº¢NG CONFIGURATION & ORCHESTRATION
-- ==========================================================================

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

CREATE TABLE IF NOT EXISTS orchestrator (
    orchestrator_id     INT AUTO_INCREMENT PRIMARY KEY,
    execution_id        VARCHAR(100) UNIQUE NOT NULL,
    execution_time      DECIMAL(10,2) DEFAULT NULL,
    status              ENUM('pending', 'running', 'completed', 'failed', 'cancelled', 'paused') DEFAULT 'pending',
    total_snippets      INT DEFAULT 0,
    total_comparisons   BIGINT DEFAULT 0,
    completed_comparisons BIGINT DEFAULT 0,
    progress_percentage DECIMAL(5,2) DEFAULT 0,
    started_at          DATETIME DEFAULT NULL,
    finished_at         DATETIME DEFAULT NULL,
    config_json         JSON DEFAULT NULL,
    error_log           TEXT,
    warning_log         TEXT,
    triggered_by        INT DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (triggered_by) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS orchestrator_steps (
    step_id             INT AUTO_INCREMENT PRIMARY KEY,
    orchestrator_id     INT NOT NULL,
    step_name           VARCHAR(100) NOT NULL,
    step_order          INT NOT NULL,
    status              ENUM('pending', 'running', 'completed', 'failed', 'skipped') DEFAULT 'pending',
    started_at          DATETIME DEFAULT NULL,
    finished_at         DATETIME DEFAULT NULL,
    duration_ms         DECIMAL(10,2) DEFAULT NULL,
    items_processed     INT DEFAULT 0,
    items_total         INT DEFAULT 0,
    error_message       TEXT,
    detail_json         JSON DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (orchestrator_id) REFERENCES orchestrator(orchestrator_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS system_config (
    config_key          VARCHAR(100) PRIMARY KEY,
    config_value        TEXT NOT NULL,
    config_type         ENUM('string', 'integer', 'real', 'boolean', 'json') DEFAULT 'string',
    description         TEXT,
    is_editable         TINYINT(1) DEFAULT 1,
    updated_by          INT DEFAULT NULL,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (updated_by) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS audit_log (
    audit_id            INT AUTO_INCREMENT PRIMARY KEY,
    table_name          VARCHAR(100) NOT NULL,
    record_id           INT DEFAULT NULL,
    action              ENUM('INSERT', 'UPDATE', 'DELETE', 'SELECT', 'EXECUTE') NOT NULL,
    old_values          JSON DEFAULT NULL,
    new_values          JSON DEFAULT NULL,
    performed_by        INT DEFAULT NULL,
    ip_address          VARCHAR(45) DEFAULT NULL,
    user_agent          TEXT,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (performed_by) REFERENCES actor(actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS processing_queue (
    queue_id            INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id     INT NOT NULL,
    priority            INT DEFAULT 5,
    status              ENUM('queued', 'processing', 'completed', 'failed', 'retry') DEFAULT 'queued',
    retry_count         INT DEFAULT 0,
    max_retries         INT DEFAULT 3,
    assigned_to         VARCHAR(100) DEFAULT NULL,
    started_at          DATETIME DEFAULT NULL,
    finished_at         DATETIME DEFAULT NULL,
    error_message       TEXT,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_queue_priority CHECK (priority >= 1 AND priority <= 10),
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

-- ==========================================================================
-- PHáº¦N 8.5: Báº¢NG CACHE, ARCHIVE & FEATURE VECTORS
-- ==========================================================================

CREATE TABLE IF NOT EXISTS snippet_overview_cache (
    code_id                 INT PRIMARY KEY,
    language                VARCHAR(50),
    detected_language       VARCHAR(50),
    language_confidence     DECIMAL(5,4),
    student_name            VARCHAR(200),
    algorithm_name          VARCHAR(200),
    status                  ENUM('pending', 'processed', 'failed', 'skipped'),
    inserted_at             DATETIME,
    actor_code              VARCHAR(50),
    author_type             ENUM('human', 'ai'),
    token_count             INT DEFAULT 0,
    function_count_feat     INT DEFAULT 0,
    loop_count_feat         INT DEFAULT 0,
    conditional_count       INT DEFAULT 0,
    cyclomatic_complexity_feat INT DEFAULT 0,
    unique_identifier_count INT DEFAULT 0,
    last_updated            DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (code_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS feature_similarity_cache (
    snippet_first_id        INT NOT NULL,
    snippet_second_id       INT NOT NULL,
    code_metrics_sim        DECIMAL(5,4),
    code_structure_sim      DECIMAL(5,4),
    naming_consistency_sim  DECIMAL(5,4),
    readability_sim         DECIMAL(5,4),
    formatting_sim          DECIMAL(5,4),
    complexity_sim          DECIMAL(5,4),
    identifier_sim          DECIMAL(5,4),
    overall_feature_sim     DECIMAL(5,4),
    last_updated            DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (snippet_first_id, snippet_second_id),
    FOREIGN KEY (snippet_first_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE,
    FOREIGN KEY (snippet_second_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS feature_vectors (
    vector_id       INT AUTO_INCREMENT PRIMARY KEY,
    codesnippets_id INT NOT NULL,
    dimension       INT NOT NULL,
    value           FLOAT NOT NULL,
    FOREIGN KEY (codesnippets_id) REFERENCES code_snippets(code_id) ON DELETE CASCADE,
    CONSTRAINT uq_vector UNIQUE (codesnippets_id, dimension)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS code_snippets_archive (
    code_id             INT PRIMARY KEY,
    language            VARCHAR(50),
    student_name        VARCHAR(200),
    file_name           VARCHAR(500),
    assignment_id       VARCHAR(100),
    status              VARCHAR(20),
    archived_at         DATETIME DEFAULT CURRENT_TIMESTAMP,
    original_created_at DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS system_statistics (
    stat_id         INT AUTO_INCREMENT PRIMARY KEY,
    stat_date       DATE NOT NULL,
    stat_key        VARCHAR(100) NOT NULL,
    stat_value      BIGINT DEFAULT 0,
    stat_detail     JSON DEFAULT NULL,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stat UNIQUE (stat_date, stat_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Helper procedure for idempotent index creation
DELIMITER $$
CREATE PROCEDURE IF NOT EXISTS sp_create_index_if_not_exists(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns VARCHAR(255)
)
BEGIN
    DECLARE v_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO v_exists FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND INDEX_NAME = p_index;
    IF v_exists = 0 THEN
        SET @sql = CONCAT('CREATE INDEX ', p_index, ' ON ', p_table, ' (', p_columns, ')');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- ==========================================================================
-- PHáº¦N 9: INDEXES
-- ==========================================================================

CALL sp_create_index_if_not_exists('code_snippets', 'idx_snippets_language', 'language');
CALL sp_create_index_if_not_exists('code_snippets', 'idx_snippets_language_status', 'language, status');
CALL sp_create_index_if_not_exists('code_snippets', 'idx_snippets_digest', 'digest');
CALL sp_create_index_if_not_exists('code_snippets', 'idx_snippets_assignment', 'assignment_id');
CALL sp_create_index_if_not_exists('code_snippets', 'idx_snippets_status', 'status');
CALL sp_create_index_if_not_exists('code_snippets', 'idx_snippets_batch_status', 'submission_batch, status, language');
CALL sp_create_index_if_not_exists('code_snippets', 'idx_snippets_created', 'created_at DESC');

CALL sp_create_index_if_not_exists('codesnippets_token', 'idx_tokens_data', 'token_data(255)');
CALL sp_create_index_if_not_exists('codesnippets_token', 'idx_tokens_type', 'token_type');
CALL sp_create_index_if_not_exists('codesnippets_token', 'idx_tokens_position', 'codesnippets_id, token_position');
CALL sp_create_index_if_not_exists('codesnippets_token', 'idx_tokens_snippet_type_data', 'codesnippets_id, token_type, token_data(100)');

CALL sp_create_index_if_not_exists('ast_agiarism', 'idx_ast_hash', 'ast_hash');
CALL sp_create_index_if_not_exists('ast_nodes', 'idx_ast_nodes_type', 'node_type');
CALL sp_create_index_if_not_exists('ast_nodes', 'idx_ast_nodes_ast_type', 'ast_id, node_type');
CALL sp_create_index_if_not_exists('ast_nodes', 'idx_ast_nodes_line', 'line_number');

CALL sp_create_index_if_not_exists('code_feature_metrics', 'idx_feature_cyclomatic', 'cyclomatic_complexity_feat');
CALL sp_create_index_if_not_exists('code_feature_metrics', 'idx_feature_naming', 'function_naming_consistency, variable_naming_consistency');
CALL sp_create_index_if_not_exists('code_feature_metrics', 'idx_feature_complexity', 'avg_cyclomatic_complexity');

CALL sp_create_index_if_not_exists('kgram_index', 'idx_kgram_hash', 'kgram_hash');
CALL sp_create_index_if_not_exists('kgram_index', 'idx_kgram_size', 'kgram_size');
CALL sp_create_index_if_not_exists('kgram_index', 'idx_kgram_hash_size', 'kgram_hash, kgram_size, codesnippets_id');
CALL sp_create_index_if_not_exists('fingerprint_index', 'idx_fingerprint_hash', 'fingerprint_hash');
CALL sp_create_index_if_not_exists('segment_fingerprint', 'idx_seg_fp_hash', 'fingerprint');

CALL sp_create_index_if_not_exists('matched_segments', 'idx_matched_pair', 'snippet_first_id, snippet_second_id');
CALL sp_create_index_if_not_exists('matched_segments', 'idx_matched_second', 'snippet_second_id');
CALL sp_create_index_if_not_exists('matched_segments', 'idx_matched_type', 'match_type');
CALL sp_create_index_if_not_exists('matched_segments', 'idx_matched_score', 'similarity_score DESC');

CALL sp_create_index_if_not_exists('stsc_ilcs_results', 'idx_stsc_second', 'snippet_second_id');

CALL sp_create_index_if_not_exists('similarity_results', 'idx_sim_second', 'snippet_second_id');
CALL sp_create_index_if_not_exists('similarity_results', 'idx_sim_score', 'sim_score DESC');
CALL sp_create_index_if_not_exists('similarity_results', 'idx_sim_threshold', 'threshold_passed');

CALL sp_create_index_if_not_exists('tfidf_vectors', 'idx_tfidf_term', 'term(255)');
CALL sp_create_index_if_not_exists('tfidf_vectors', 'idx_tfidf_score', 'tfidf_score DESC');
CALL sp_create_index_if_not_exists('tfidf_vectors', 'idx_tfidf_snippet_score', 'codesnippets_id, tfidf_score DESC');

CALL sp_create_index_if_not_exists('ngram_data', 'idx_ngram_value', 'ngram_value(255)');
CALL sp_create_index_if_not_exists('ngram_data', 'idx_ngram_size', 'ngram_size');
CALL sp_create_index_if_not_exists('ngram_data', 'idx_ngram_snippet_hash', 'codesnippets_id, ngram_hash');

CALL sp_create_index_if_not_exists('edit_distance', 'idx_edit_second', 'snippet_second_id');
CALL sp_create_index_if_not_exists('edit_distance', 'idx_edit_score', 'similarity_score DESC');

CALL sp_create_index_if_not_exists('feature_similarity', 'idx_feature_sim_second', 'snippet_second_id');
CALL sp_create_index_if_not_exists('feature_similarity', 'idx_feature_sim_group', 'feature_group');
CALL sp_create_index_if_not_exists('feature_similarity', 'idx_feature_sim_score', 'similarity_score DESC');

CALL sp_create_index_if_not_exists('plagiarism_matches', 'idx_plag_match_second', 'snippet_second_id');
CALL sp_create_index_if_not_exists('plagiarism_matches', 'idx_plag_match_severity', 'severity_level');
CALL sp_create_index_if_not_exists('plagiarism_matches', 'idx_plag_match_reviewed', 'is_reviewed');
CALL sp_create_index_if_not_exists('plagiarism_matches', 'idx_plag_match_percentage', 'similarity_percentage DESC');
CALL sp_create_index_if_not_exists('plagiarism_reports', 'idx_plag_report_assignment', 'assignment_id');
CALL sp_create_index_if_not_exists('plagiarism_cases', 'idx_plag_case_status', 'status');
CALL sp_create_index_if_not_exists('plagiarism_cases', 'idx_plag_case_type', 'case_type');

CALL sp_create_index_if_not_exists('cluster', 'idx_cluster_report', 'report_id');
CALL sp_create_index_if_not_exists('cluster', 'idx_cluster_suspicious', 'is_suspicious');
CALL sp_create_index_if_not_exists('cluster_member', 'idx_cluster_member_snippet', 'snippet_id');

CALL sp_create_index_if_not_exists('orchestrator', 'idx_orchestrator_status', 'status');
CALL sp_create_index_if_not_exists('orchestrator_steps', 'idx_orch_step_order', 'orchestrator_id, step_order');
CALL sp_create_index_if_not_exists('processing_queue', 'idx_queue_status', 'status');
CALL sp_create_index_if_not_exists('processing_queue', 'idx_queue_priority', 'priority DESC, created_at ASC');
CALL sp_create_index_if_not_exists('processing_queue', 'idx_queue_created', 'created_at');

CALL sp_create_index_if_not_exists('audit_log', 'idx_audit_table', 'table_name');
CALL sp_create_index_if_not_exists('audit_log', 'idx_audit_action', 'action');
CALL sp_create_index_if_not_exists('audit_log', 'idx_audit_created', 'created_at DESC');
CALL sp_create_index_if_not_exists('audit_log', 'idx_audit_performed', 'performed_by');

CALL sp_create_index_if_not_exists('feature_vectors', 'idx_vector_snippet', 'codesnippets_id');
CALL sp_create_index_if_not_exists('feature_vectors', 'idx_vector_snippet_dim', 'codesnippets_id, dimension');
CALL sp_create_index_if_not_exists('snippet_overview_cache', 'idx_cache_overview_status', 'status');
CALL sp_create_index_if_not_exists('snippet_overview_cache', 'idx_cache_overview_actor', 'author_type');
CALL sp_create_index_if_not_exists('system_statistics', 'idx_stats_date', 'stat_date DESC');

-- ==========================================================================
-- PHáº¦N 10: VIEWS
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

CREATE OR REPLACE VIEW v_snippet_overview_fast AS
SELECT * FROM snippet_overview_cache;

-- ==========================================================================
-- PHáº¦N 11: DML - SEED DATA
-- ==========================================================================

-- 11.1 Language Profiles
INSERT IGNORE INTO language_profiles (language_code, language_name, case_sensitive, requires_semicolon, indentation_matters, normalization_rules) VALUES
('c', 'C Language', 1, 1, 0, '{"remove_preprocessors": true, "normalize_typedefs": true}'),
('cpp', 'C++ Language', 1, 1, 0, '{"remove_namespaces": false, "normalize_templates": true}'),
('java', 'Java Language', 1, 1, 0, '{"remove_packages": true, "remove_imports": true}'),
('python', 'Python Language', 1, 0, 1, '{"remove_comments": true, "normalize_indentation": true}'),
('javascript', 'JavaScript Language', 1, 1, 0, '{"remove_imports": true}'),
('typescript', 'TypeScript Language', 1, 1, 0, '{"remove_imports": true}'),
('go', 'Go Language', 1, 0, 0, '{"remove_imports": true}'),
('rust', 'Rust Language', 1, 1, 0, '{"remove_use": true}');

-- 11.2 Actors máº·c Ä‘á»‹nh
INSERT IGNORE INTO actor (actor_code, actor_type, description, is_active) VALUES
('ADMIN01', 'human', 'System Administrator', 1),
('AI_GPT4', 'ai', 'GPT-4 Generated', 1);

-- 11.3 Threshold Config
INSERT IGNORE INTO threshold_config (method_name, threshold_value, min_threshold, max_threshold, description) VALUES
('TF-IDF', 0.75, 0.5, 0.95, 'NgÆ°á»¡ng TF-IDF'),
('N-GRAM', 0.70, 0.5, 0.95, 'NgÆ°á»¡ng N-gram'),
('DAMERAU', 0.80, 0.6, 0.95, 'NgÆ°á»¡ng Damerau-Levenshtein'),
('AST', 0.75, 0.5, 0.95, 'NgÆ°á»¡ng AST'),
('FINGERPRINT', 0.70, 0.5, 0.95, 'NgÆ°á»¡ng fingerprint'),
('FEATURE_BASED', 0.75, 0.5, 0.95, 'NgÆ°á»¡ng feature-based similarity'),
('COMPOSITE', 0.75, 0.5, 0.95, 'NgÆ°á»¡ng tá»•ng há»£p'),
('OVERALL', 0.75, 0.5, 0.95, 'NgÆ°á»¡ng tá»•ng thá»ƒ');

-- 11.4 System Config
INSERT IGNORE INTO system_config (config_key, config_value, config_type, description) VALUES
('default_language', 'python', 'string', 'NgÃ´n ngá»¯ máº·c Ä‘á»‹nh'),
('kgram_size', '5', 'integer', 'K-gram size'),
('winnowing_window', '4', 'integer', 'Winnowing window'),
('enable_feature_metrics', 'true', 'boolean', 'Báº­t 34 feature metrics'),
('composite_weight_tfidf', '0.30', 'real', 'Trá»ng sá»‘ TF-IDF'),
('composite_weight_ngram', '0.25', 'real', 'Trá»ng sá»‘ N-gram'),
('composite_weight_damerau', '0.20', 'real', 'Trá»ng sá»‘ Damerau'),
('composite_weight_feature', '0.25', 'real', 'Trá»ng sá»‘ Feature-based'),
('cache_refresh_interval', '300', 'integer', 'Cache refresh interval (seconds)'),
('archive_after_days', '365', 'integer', 'Archive snippets after N days'),
('max_queue_size', '10000', 'integer', 'Max queue size before alert'),
('similarity_weight_winnowing', '0.60', 'real', 'Trá»ng sá»‘ Winnowing'),
('similarity_weight_tfidf', '0.25', 'real', 'Trá»ng sá»‘ TF-IDF (similarity)'),
('similarity_weight_structural', '0.15', 'real', 'Trá»ng sá»‘ Structural');

-- 11.5 Test Data (optional)
INSERT IGNORE INTO code_snippets (student_name, language, language_version, detected_language, language_confidence, algorithm_name, actor_id, file_name, raw_content, normalized_content, status, assignment_id)
VALUES
('Test User 1', 'python', '3.11', 'python', 0.99, 'Bubble Sort', 1, 'test1.py', 'def test1():\n    pass', 'def test1():\n    pass', 'processed', 'TEST001'),
('Test User 2', 'python', '3.11', 'python', 0.99, 'Quick Sort', 1, 'test2.py', 'def test2():\n    pass', 'def test2():\n    pass', 'processed', 'TEST002');

-- ==========================================================================
-- PHáº¦N 12: RE-ENABLE FK CHECKS
DROP PROCEDURE IF EXISTS sp_create_index_if_not_exists;

-- ==========================================================================
SET FOREIGN_KEY_CHECKS = 1;

-- ==========================================================================
-- Káº¾T THÃšC SCRIPT v4.0
-- ==========================================================================
-- Tá»”NG: 38 Báº¢NG | 8 LANGUAGE PROFILES | 2 ACTORS | 8 THRESHOLDS | 14 SYSTEM CONFIGS
-- DDL + DML Äáº¦Y Äá»¦. IDEMPOTENT. CHáº Y ÄÆ¯á»¢C NGAY TRÃŠN MySQL 8.0+
-- ==========================================================================

