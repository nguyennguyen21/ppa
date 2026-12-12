-- ============================================================================
--  PPA - HE THONG PHAT HIEN DAO VAN CODE (Code Plagiarism Detection System)
--  FILE      : schema_complete_v5.3_final.sql
--  VERSION   : 5.3 FINAL
--  DB ENGINE : MySQL 8.0+ / InnoDB / utf8mb4
--  NGAY      : 2026-12-10
--  ---------------------------------------------------------------------------
--  NOI DUNG DAY DU: DDL + DML + VIEW + FUNCTION + PROCEDURE + TRIGGER + EVENT
--  ---------------------------------------------------------------------------
--  !!! CANH BAO / WARNING
--  Script nay DROP va TAO LAI TOAN BO database => MAT TOAN BO DU LIEU CU.
--  Neu chi muon nang cap CSDL dang chay (giu du lieu), hay dung:
--      - PHAN 9 + PHAN 10 trong chinh file nay (idempotent, chi them cot/index/bang moi),
--        hoac file schema_upgrade_v5.0.sql cho duong nang cap cu.
--  ---------------------------------------------------------------------------
--  CAU TRUC FILE
--      PHAN 0 : Thong tin chuan hoa & lich su phien ban
--      PHAN 1 : Khoi tao database
--      PHAN 2 : Don dep toan bo object cu (event / view / routine / table)
--      PHAN 3 : DDL 30 bang chuan hoa (kem rang buoc PK/FK/UNIQUE/CHECK/INDEX)
--      PHAN 4 : VIEW (7 view)
--      PHAN 5 : FUNCTION (12) + PROCEDURE (4)
--      PHAN 6 : TRIGGER (14) + EVENT (3)  (mot phan trigger nam ngay sau bang)
--      PHAN 7 : DML du lieu mau (language, language_profiles, threshold_config)
--      PHAN 8 : Kiem tra sau khi cai dat
--      PHAN 9 : NANG CAP v5.1 -> v5.2 (chi them, idempotent, giu du lieu)
--      PHAN 10: NANG CAP v5.2 -> v5.3 (3 bang tim kiem ma nguon Internet)
--
--  THU TU THUC THI: chay tu tren xuong duoi, khong can chinh sua.
--  Script idempotent: co the chay lai nhieu lan.
-- ============================================================================
--
--  ==========================================================================
--  PHAN 0. CHUAN HOA DU LIEU (NORMALIZATION)
--  ==========================================================================
--  1NF (nguyen tu):
--      * Loai bo cot rac `code_snippets.luru_b0_c2_l6u` (sinh ra do loi encoding).
--      * Moi cot chi chua 1 gia tri nguyen tu.
--      * Cac cot JSON (positions, old_values, new_values, normalization_rules,
--        detail_json, ast_json, details, weight_config, stat_detail) duoc dung
--        nhu mot tai lieu JSON nguyen tu (atomic document), KHONG dung de
--        nhet nhieu gia tri cua cung mot thuoc tinh.
--      * Cac bang index tong hop (fingerprint_index.kgram_hashes/snippet_ids)
--        la payload cua mot chi muc dao (inverted index) va duoc ghi chu ro
--        la phi chuan hoa co chu dich (xem muc "Controlled denormalization").
--
--  2NF (phu thuoc day du vao khoa):
--      * Tat ca bang dung khoa don (surrogate PK) => khong co phu thuoc bo phan.
--      * Cac bang co UNIQUE phuc hop (uq_plag_pair, uq_sim_pair_method,
--        uq_stsc_pair_algo, uq_stat, uq_feature_snippet) chi rang buoc duy nhat,
--        khong tham gia khoa chinh.
--
--  3NF (khong co phu thuoc bac cau):
--      * code_snippets.language_family        -> da tach sang language.language_family
--      * language_profiles.language_name      -> da tach sang language.language_name
--      * language_profiles.is_active          -> da tach sang language.is_active
--      * kgram_index.kgram_value              -> da tach sang kgram.kgram_value
--      * kgram_index.kgram_size               -> da tach sang kgram.kgram_size
--      * codesnippets_token.total_token_count -> da loai bo (tinh bang COUNT(*))
--      * code_snippets.language               -> FK toi language.language_code
--      * language_profiles.language_code      -> FK toi language.language_code
--
--  BCNF:
--      * Sau khi loai bo cac phu thuoc bac cau, moi bang chi con 1 candidate key
--        (khoa chinh). Cac bang 1:1 (language_profiles) dung UNIQUE + FK.
--
--  Controlled denormalization (phi chuan hoa CO CHU DICH - co tai lieu):
--      * cluster.member_count / average_similarity / density : duoc trigger
--        trg_update_cluster_count_insert/delete cap nhat tu cluster_member.
--      * plagiarism_matches.similarity_first_percentage /
--        similarity_second_percentage : snapshot tai thoi diem so sanh.
--      * codesnippets_token.token_count : tan suat xuat hien (vật hoá de truy van).
--      * code_advanced_metrics / code_feature_metrics : ket qua do luong (metrics),
--        khong phai du lieu nguon.
--      * ast_agiarism.ast_json + ast_nodes : cay AST day du + ban phang de truy van.
--      * code_snippets_archive : ban sao luu tru (archive) co chu dich.
--      * fingerprint_index.* (JSON) : chi muc dao phuc vu tim kiem nhanh.
--      => Day la cac truong hop duoc chap nhan trong thiet ke CSDL thuc te,
--         khong phai vi pham chuan hoa do thieu sot.
--
--  ==========================================================================
--  LICH SU PHIEN BAN
--  ==========================================================================
--  v3.2  : 38 bang goc + view + trigger + function + procedure + event.
--  v3.3  : bo sung bang kgram, language, language_profiles; view v_snippet_overview.
--  v4.0  : hop nhat script day du, chuan hoa chi muc, bo sung check constraint.
--  v4.1  : loai bo circular FK actor.code_id; drop feature_vectors,
--          snippet_overview_cache, v_snippet_overview_fast; drop 13 bang dead
--          (edit_distance, feature_similarity, feature_similarity_cache,
--           orchestrator, orchestrator_steps, plagiarism_cases, plagiarism_reports,
--           preprocessing_log, segment_fingerprint, syntax_rules, syntaxrule_group,
--           system_config, threshold_config) => con 25 bang.
--  v5.0  : chuan hoa 3NF/BCNF (language_family, language_profiles dup,
--          kgram_index dup, total_token_count), them FK language,
--          xoa cac object DB con tro toi bang da drop.
--  v5.1  : BAN FINAL - hop nhat toan bo DDL + DML + view + routine + trigger
--          + event; chuan hoa lai header; bo sung kiem tra sau cai dat;
--          KHoi phuc threshold_config (fix bug trigger trg_validate_threshold
--          doc nguong tu bang nay khi INSERT/UPDATE similarity_results)
--          => 26 bang, kem 6 profile ngon ngu bo sung (9..14).
--  v5.2  : BAN FINAL - CHI BO SUNG (khong xoa/khong bot object hay cot cu):
--          + actor.actor_type: them nhan 'unknown', default doi sang 'unknown'.
--          + code_snippets: them algorithm_type, problem_name (luu ket qua
--            nhan dien thuat toan 3 truong, khong dung lai algorithm_name).
--          + code_feature_metrics: them 15 cot dac trung lexical/stylometric
--            (feature_version 1.1.0-lexical): average_token_length,
--            comment_word_density, doc_comment_ratio, function_length_std_dev,
--            identifier_entropy, indentation_variance, inline_comment_ratio,
--            io_statement_count, line_length_std_dev, magic_number_ratio,
--            max_line_length, modern_cpp_feature_count, range_for_count,
--            token_count, unique_token_ratio.
--          + code_origin_classification: them index idx_origin_snippet_created
--            (codesnippets_id, created_at DESC, classification_id DESC) phuc vu
--            truy van "ban ghi moi nhat" va upsert 1 ban ghi/snippet.
--          + Them bang analysis_jobs (job phan tich bat dong bo).
--          + DML: quy tac gan nhan lai actor theo ten file (AI_* / SV_*),
--            don ban ghi classification trung (giu ban ghi moi nhat).
--          => 27 bang.
--  v5.3  : BAN FINAL - CHI BO SUNG (khong xoa/khong bot object hay cot cu):
--          + 3 bang tim kiem ma nguon Internet:
--            internet_search_jobs, external_code_sources, external_code_matches.
--          + FK: job.snippet_id -> code_snippets.code_id (ON DELETE CASCADE);
--            match.search_job_id -> internet_search_jobs.id (ON DELETE CASCADE);
--            match.source_id -> external_code_sources.id (ON DELETE RESTRICT).
--          => 30 bang.
-- ============================================================================

-- ============================================================================
--  PHAN 1. KHOI TAO DATABASE
-- ============================================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
SET UNIQUE_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `code_plagiarism_db`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE `code_plagiarism_db`;

-- ============================================================================
--  PHAN 2. DON DEP TOAN BO OBJECT CU (chay lai nhieu lan khong loi)
-- ============================================================================

-- 2.1. Events
DROP EVENT IF EXISTS `ev_refresh_cache`;
DROP EVENT IF EXISTS `ev_daily_stats`;
DROP EVENT IF EXISTS `ev_weekly_archive`;
DROP EVENT IF EXISTS `ev_reset_stuck_queue`;

-- 2.2. Views (ca view cu da bi loai bo o cac phien ban truoc)
DROP VIEW IF EXISTS `v_db_health`;
DROP VIEW IF EXISTS `v_feature_metrics_full`;
DROP VIEW IF EXISTS `v_feature_similarity_summary`;
DROP VIEW IF EXISTS `v_human_vs_ai_by_language`;
DROP VIEW IF EXISTS `v_ngram_corpus_stats`;
DROP VIEW IF EXISTS `v_plagiarism_matches_detail`;
DROP VIEW IF EXISTS `v_processing_stats`;
DROP VIEW IF EXISTS `v_snippet_overview`;
DROP VIEW IF EXISTS `v_snippet_overview_fast`;
DROP VIEW IF EXISTS `v_tfidf_document_stats`;

-- 2.3. Routines (function + procedure)
DROP FUNCTION  IF EXISTS `fn_avg_function_name_length`;
DROP FUNCTION  IF EXISTS `fn_calculate_composite_similarity`;
DROP FUNCTION  IF EXISTS `fn_calculate_digest`;
DROP FUNCTION  IF EXISTS `fn_calculate_tfidf`;
DROP FUNCTION  IF EXISTS `fn_check_threshold`;
DROP FUNCTION  IF EXISTS `fn_cosine_similarity_json`;
DROP FUNCTION  IF EXISTS `fn_cosine_similarity_vector`;
DROP FUNCTION  IF EXISTS `fn_count_non_whitespace_lines`;
DROP FUNCTION  IF EXISTS `fn_count_unique_identifiers`;
DROP FUNCTION  IF EXISTS `fn_count_words`;
DROP FUNCTION  IF EXISTS `fn_estimate_cyclomatic`;
DROP FUNCTION  IF EXISTS `fn_generate_execution_id`;
DROP FUNCTION  IF EXISTS `fn_whitespace_ratio`;

DROP PROCEDURE IF EXISTS `sp_archive_old_data`;
DROP PROCEDURE IF EXISTS `sp_check_health`;
DROP PROCEDURE IF EXISTS `sp_collect_daily_stats`;
DROP PROCEDURE IF EXISTS `sp_refresh_feature_similarity_cache`;
DROP PROCEDURE IF EXISTS `sp_reset_stuck_queue`;

-- 2.4. Tables (30 bang hien hanh + toan bo bang legacy da bi loai bo)
DROP TABLE IF EXISTS `actor`;
DROP TABLE IF EXISTS `analysis_jobs`;
DROP TABLE IF EXISTS `ast_agiarism`;
DROP TABLE IF EXISTS `ast_nodes`;
DROP TABLE IF EXISTS `audit_log`;
DROP TABLE IF EXISTS `cluster`;
DROP TABLE IF EXISTS `cluster_member`;
DROP TABLE IF EXISTS `code_advanced_metrics`;
DROP TABLE IF EXISTS `code_feature_metrics`;
DROP TABLE IF EXISTS `code_origin_classification`;
DROP TABLE IF EXISTS `code_snippets`;
DROP TABLE IF EXISTS `code_snippets_archive`;
DROP TABLE IF EXISTS `codesnippets_token`;
DROP TABLE IF EXISTS `fingerprint_index`;
DROP TABLE IF EXISTS `kgram`;
DROP TABLE IF EXISTS `kgram_index`;
DROP TABLE IF EXISTS `language`;
DROP TABLE IF EXISTS `language_profiles`;
DROP TABLE IF EXISTS `matched_segments`;
DROP TABLE IF EXISTS `ngram_data`;
DROP TABLE IF EXISTS `plagiarism_matches`;
DROP TABLE IF EXISTS `processing_queue`;
DROP TABLE IF EXISTS `similarity_results`;
DROP TABLE IF EXISTS `stsc_ilcs_results`;
DROP TABLE IF EXISTS `system_statistics`;
DROP TABLE IF EXISTS `threshold_config`;
DROP TABLE IF EXISTS `tfidf_vectors`;

-- Legacy tables (da bi loai bo - chi de don dep CSDL cu)
-- Luu y: threshold_config KHONG con phai legacy (v5.1 khoi phuc tro lai
-- cho trigger trg_validate_threshold / trg_validate_threshold_update).
-- system_config van la legacy (khong con thu tao nao chieu toi no).
DROP TABLE IF EXISTS `edit_distance`;
DROP TABLE IF EXISTS `feature_similarity`;
DROP TABLE IF EXISTS `feature_similarity_cache`;
DROP TABLE IF EXISTS `feature_vectors`;
DROP TABLE IF EXISTS `orchestrator`;
DROP TABLE IF EXISTS `orchestrator_steps`;
DROP TABLE IF EXISTS `plagiarism_cases`;
DROP TABLE IF EXISTS `plagiarism_reports`;
DROP TABLE IF EXISTS `preprocessing_log`;
DROP TABLE IF EXISTS `segment_fingerprint`;
DROP TABLE IF EXISTS `snippet_overview_cache`;
DROP TABLE IF EXISTS `syntax_rules`;
DROP TABLE IF EXISTS `syntaxrule_group`;
DROP TABLE IF EXISTS `system_config`;
DROP TABLE IF EXISTS `v_snippet_overview_fast`;

-- 2.5. Bang bo sung v5.3 - Tim kiem ma nguon tren Internet.
--      Thu tu DROP: bang con (matches) -> bang cha (sources/jobs).
DROP TABLE IF EXISTS `external_code_matches`;
DROP TABLE IF EXISTS `external_code_sources`;
DROP TABLE IF EXISTS `internet_search_jobs`;

-- ============================================================================
--  PHAN 3. DDL 30 BANG CHUAN HOA
--  PHAN 4. VIEW          (7 view)
--  PHAN 5. FUNCTION (12) + PROCEDURE (4)
--  PHAN 6. TRIGGER (14) + EVENT (3)
--  PHAN 9. NANG CAP v5.1 -> v5.2 (chi them, idempotent, giu du lieu)
--  (toan bo duoc sinh tu schema hien hanh, giu nguyen 100% dinh nghia goc;
--   thu tu: bang + trigger -> view -> event -> routine)
-- ============================================================================


-- ----- BAT DAU PHAN DDL SINH TU SCHEMA HIEN HANH -----

/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `actor`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `actor` (
  `actor_id` int NOT NULL AUTO_INCREMENT,
  `actor_code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `actor_type` enum('human','ai','unknown') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'unknown',
  `description` text COLLATE utf8mb4_unicode_ci,
  `is_active` tinyint(1) DEFAULT '1',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`actor_id`),
  UNIQUE KEY `actor_code` (`actor_code`)
) ENGINE=InnoDB AUTO_INCREMENT=129 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_audit_actor_insert` AFTER INSERT ON `actor` FOR EACH ROW BEGIN
    INSERT INTO audit_log (table_name, record_id, action, new_values)
    VALUES ('actor', NEW.actor_id, 'INSERT', JSON_OBJECT('c', NEW.actor_code, 't', NEW.actor_type));
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_audit_actor_update` AFTER UPDATE ON `actor` FOR EACH ROW BEGIN
    IF OLD.actor_type != NEW.actor_type OR OLD.is_active != NEW.is_active THEN
        INSERT INTO audit_log (table_name, record_id, action, old_values, new_values)
        VALUES ('actor', NEW.actor_id, 'UPDATE', 
                JSON_OBJECT('t', OLD.actor_type, 'a', OLD.is_active), 
                JSON_OBJECT('t', NEW.actor_type, 'a', NEW.is_active));
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
-- ============================================================================
--  BANG BO SUNG v5.2: analysis_jobs
--  Job phan tich bat dong bo (AST / SIMILARITY / TOKEN_CLONE). Bang nay truoc
--  day do Hibernate tao tu dong; dua vao script de ban cai moi day du.
--  Khong dat FK de job co the ton tai doc lap voi vong doi snippet.
-- ============================================================================
DROP TABLE IF EXISTS `analysis_jobs`;
CREATE TABLE `analysis_jobs` (
  `job_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `assignment_id` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `attempts` int DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `error_message` text COLLATE utf8mb4_unicode_ci,
  `finished_at` datetime(6) DEFAULT NULL,
  `result_json` longtext COLLATE utf8mb4_unicode_ci,
  `started_at` datetime(6) DEFAULT NULL,
  `status` enum('COMPLETED','FAILED','QUEUED','RUNNING') COLLATE utf8mb4_unicode_ci NOT NULL,
  `threshold_value` double DEFAULT NULL,
  `job_type` enum('AST','SIMILARITY','TOKEN_CLONE') COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`job_id`),
  KEY `idx_analysis_job_status` (`status`,`created_at`),
  KEY `idx_analysis_job_assignment` (`assignment_id`),
  KEY `idx_analysis_job_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
DROP TABLE IF EXISTS `ast_agiarism`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ast_agiarism` (
  `ast_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `ast_node_count` int NOT NULL DEFAULT '0',
  `ast_depth` int DEFAULT NULL,
  `ast_leaf_count` int DEFAULT NULL,
  `ast_branch_count` int DEFAULT NULL,
  `ast_json` json DEFAULT NULL,
  `ast_hash` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `parser_used` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT 'YYParser',
  `parser_version` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `parsing_time_ms` decimal(10,2) DEFAULT NULL,
  `is_valid` tinyint(1) DEFAULT '1',
  `parse_errors` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`ast_id`),
  KEY `codesnippets_id` (`codesnippets_id`),
  KEY `idx_ast_hash` (`ast_hash`),
  CONSTRAINT `ast_agiarism_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=176 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `ast_nodes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ast_nodes` (
  `node_id` int NOT NULL AUTO_INCREMENT,
  `ast_id` int NOT NULL,
  `node_type` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `node_value` text COLLATE utf8mb4_unicode_ci,
  `parent_node_id` int DEFAULT NULL,
  `depth_level` int DEFAULT '0',
  `position_start` int DEFAULT NULL,
  `position_end` int DEFAULT NULL,
  `line_number` int DEFAULT NULL,
  `children_count` int DEFAULT '0',
  `node_hash` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `details` json DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`node_id`),
  KEY `parent_node_id` (`parent_node_id`),
  KEY `idx_ast_nodes_type` (`node_type`),
  KEY `idx_ast_nodes_ast_type` (`ast_id`,`node_type`),
  KEY `idx_ast_nodes_line` (`line_number`),
  CONSTRAINT `ast_nodes_ibfk_1` FOREIGN KEY (`ast_id`) REFERENCES `ast_agiarism` (`ast_id`) ON DELETE CASCADE,
  CONSTRAINT `ast_nodes_ibfk_2` FOREIGN KEY (`parent_node_id`) REFERENCES `ast_nodes` (`node_id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=9104 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `audit_log` (
  `audit_id` int NOT NULL AUTO_INCREMENT,
  `table_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `record_id` int DEFAULT NULL,
  `action` enum('INSERT','UPDATE','DELETE','SELECT','EXECUTE') COLLATE utf8mb4_unicode_ci NOT NULL,
  `old_values` json DEFAULT NULL,
  `new_values` json DEFAULT NULL,
  `performed_by` int DEFAULT NULL,
  `ip_address` varchar(45) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `user_agent` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`audit_id`),
  KEY `idx_audit_table` (`table_name`),
  KEY `idx_audit_action` (`action`),
  KEY `idx_audit_created` (`created_at` DESC),
  KEY `idx_audit_performed` (`performed_by`),
  KEY `idx_audit_table_created` (`table_name`,`created_at` DESC),
  CONSTRAINT `audit_log_ibfk_1` FOREIGN KEY (`performed_by`) REFERENCES `actor` (`actor_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1563 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `cluster`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cluster` (
  `cluster_id` int NOT NULL AUTO_INCREMENT,
  `cluster_name` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `cluster_algorithm` enum('hierarchical','dbscan','kmeans','agglomerative') COLLATE utf8mb4_unicode_ci DEFAULT 'hierarchical',
  `average_similarity` decimal(5,4) DEFAULT NULL,
  `member_count` int DEFAULT '0',
  `density` decimal(5,4) DEFAULT NULL,
  `is_suspicious` tinyint(1) DEFAULT '0',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`cluster_id`),
  KEY `idx_cluster_suspicious` (`is_suspicious`),
  CONSTRAINT `chk_cluster_sim` CHECK (((`average_similarity` is null) or ((`average_similarity` >= 0) and (`average_similarity` <= 1))))
) ENGINE=InnoDB AUTO_INCREMENT=15 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `cluster_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cluster_member` (
  `cluster_member_id` int NOT NULL AUTO_INCREMENT,
  `cluster_id` int NOT NULL,
  `snippet_id` int NOT NULL,
  `role_in_cluster` enum('original','suspect','reference','member','outlier') COLLATE utf8mb4_unicode_ci DEFAULT 'member',
  `similarity_to_center` decimal(5,4) DEFAULT NULL,
  `joined_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`cluster_member_id`),
  KEY `cluster_id` (`cluster_id`),
  KEY `idx_cluster_member_snippet` (`snippet_id`),
  CONSTRAINT `cluster_member_ibfk_1` FOREIGN KEY (`cluster_id`) REFERENCES `cluster` (`cluster_id`) ON DELETE CASCADE,
  CONSTRAINT `cluster_member_ibfk_2` FOREIGN KEY (`snippet_id`) REFERENCES `code_snippets` (`code_id`)
) ENGINE=InnoDB AUTO_INCREMENT=784 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_update_cluster_count_insert` AFTER INSERT ON `cluster_member` FOR EACH ROW BEGIN
    UPDATE cluster SET member_count = (SELECT COUNT(*) FROM cluster_member WHERE cluster_id = NEW.cluster_id), updated_at = NOW() WHERE cluster_id = NEW.cluster_id;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_update_cluster_count_delete` AFTER DELETE ON `cluster_member` FOR EACH ROW BEGIN
    UPDATE cluster SET member_count = (SELECT COUNT(*) FROM cluster_member WHERE cluster_id = OLD.cluster_id), updated_at = NOW() WHERE cluster_id = OLD.cluster_id;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
DROP TABLE IF EXISTS `code_advanced_metrics`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `code_advanced_metrics` (
  `metric_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `lines_of_code` int DEFAULT '0',
  `lines_of_comment` int DEFAULT '0',
  `lines_of_blank` int DEFAULT '0',
  `cyclomatic_complexity` int DEFAULT '0',
  `halstead_volume` decimal(10,2) DEFAULT NULL,
  `halstead_difficulty` decimal(10,2) DEFAULT NULL,
  `halstead_effort` decimal(10,2) DEFAULT NULL,
  `maintainability_index` decimal(10,2) DEFAULT NULL,
  `cognitive_complexity` int DEFAULT '0',
  `code_smell_count` int DEFAULT '0',
  `duplication_ratio` decimal(5,4) DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`metric_id`),
  KEY `codesnippets_id` (`codesnippets_id`),
  CONSTRAINT `code_advanced_metrics_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=237 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `code_feature_metrics`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `code_feature_metrics` (
  `feature_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `interpolated_string_count` int DEFAULT '0',
  `statement_count` int DEFAULT '0',
  `line_count` int DEFAULT '0',
  `total_lines` int DEFAULT '0',
  `non_whitespace_lines` int DEFAULT '0',
  `function_count_feat` int DEFAULT '0',
  `variable_count_feat` int DEFAULT '0',
  `parameter_count` int DEFAULT '0',
  `loop_count_feat` int DEFAULT '0',
  `conditional_count` int DEFAULT '0',
  `average_line_length` decimal(10,2) DEFAULT '0.00',
  `blank_line_ratio` decimal(5,4) DEFAULT '0.0000',
  `namespace_count` int DEFAULT '0',
  `expression_statement_count` int DEFAULT '0',
  `function_length_avg` decimal(10,2) DEFAULT '0.00',
  `function_length_max` int DEFAULT '0',
  `nesting_depth_avg` decimal(10,2) DEFAULT '0.00',
  `nesting_depth_max` int DEFAULT '0',
  `return_statement_count` int DEFAULT '0',
  `class_count_feat` int DEFAULT '0',
  `control_structure_count` int DEFAULT '0',
  `indentation_consistency` decimal(5,4) DEFAULT '0.0000',
  `function_naming_consistency` decimal(5,4) DEFAULT '0.0000',
  `variable_naming_consistency` decimal(5,4) DEFAULT '0.0000',
  `class_naming_consistency` decimal(5,4) DEFAULT '0.0000',
  `constant_naming_consistency` decimal(5,4) DEFAULT '0.0000',
  `comment_ratio` decimal(5,4) DEFAULT '0.0000',
  `comment_count_feat` int DEFAULT '0',
  `function_name_length_avg` decimal(10,2) DEFAULT '0.00',
  `variable_name_length_avg` decimal(10,2) DEFAULT '0.00',
  `whitespace_ratio` decimal(5,4) DEFAULT '0.0000',
  `cyclomatic_complexity_feat` int DEFAULT '0',
  `avg_cyclomatic_complexity` decimal(10,2) DEFAULT '0.00',
  `unique_identifier_count` int DEFAULT '0',
  `feature_version` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT '1.0',
  `calculation_time_ms` decimal(10,2) DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `average_token_length` decimal(8,2) DEFAULT NULL,
  `comment_word_density` decimal(8,4) DEFAULT NULL,
  `doc_comment_ratio` decimal(5,4) DEFAULT NULL,
  `function_length_std_dev` decimal(10,2) DEFAULT NULL,
  `identifier_entropy` decimal(8,4) DEFAULT NULL,
  `indentation_variance` decimal(10,4) DEFAULT NULL,
  `inline_comment_ratio` decimal(5,4) DEFAULT NULL,
  `io_statement_count` int DEFAULT NULL,
  `line_length_std_dev` decimal(10,2) DEFAULT NULL,
  `magic_number_ratio` decimal(5,4) DEFAULT NULL,
  `max_line_length` int DEFAULT NULL,
  `modern_cpp_feature_count` int DEFAULT NULL,
  `range_for_count` int DEFAULT NULL,
  `token_count` int DEFAULT NULL,
  `unique_token_ratio` decimal(5,4) DEFAULT NULL,
  PRIMARY KEY (`feature_id`),
  UNIQUE KEY `uq_feature_snippet` (`codesnippets_id`),
  KEY `idx_feature_cyclomatic` (`cyclomatic_complexity_feat`),
  KEY `idx_feature_naming` (`function_naming_consistency`,`variable_naming_consistency`),
  KEY `idx_feature_complexity` (`avg_cyclomatic_complexity`),
  KEY `idx_feature_readability` (`comment_ratio`,`function_name_length_avg`),
  KEY `idx_feature_structure` (`nesting_depth_max`,`control_structure_count`),
  CONSTRAINT `code_feature_metrics_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=241 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `code_origin_classification`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `code_origin_classification` (
  `classification_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `accuracy` decimal(5,4) DEFAULT NULL,
  `precision_macro` decimal(5,4) DEFAULT NULL,
  `precision_micro` decimal(5,4) DEFAULT NULL,
  `recall` decimal(5,4) DEFAULT NULL,
  `f1_score` decimal(5,4) DEFAULT NULL,
  `inference_time_ms` decimal(10,2) DEFAULT NULL,
  `model_used` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `model_version` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `predicted_origin` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `confidence_score` decimal(5,4) DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`classification_id`),
  KEY `codesnippets_id` (`codesnippets_id`),
  KEY `idx_origin_snippet_created` (`codesnippets_id`,`created_at` DESC,`classification_id` DESC),
  CONSTRAINT `code_origin_classification_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE,
  CONSTRAINT `chk_accuracy` CHECK (((`accuracy` is null) or ((`accuracy` >= 0) and (`accuracy` <= 1)))),
  CONSTRAINT `chk_f1` CHECK (((`f1_score` is null) or ((`f1_score` >= 0) and (`f1_score` <= 1)))),
  CONSTRAINT `chk_precision_macro` CHECK (((`precision_macro` is null) or ((`precision_macro` >= 0) and (`precision_macro` <= 1)))),
  CONSTRAINT `chk_precision_micro` CHECK (((`precision_micro` is null) or ((`precision_micro` >= 0) and (`precision_micro` <= 1)))),
  CONSTRAINT `chk_recall` CHECK (((`recall` is null) or ((`recall` >= 0) and (`recall` <= 1))))
) ENGINE=InnoDB AUTO_INCREMENT=784 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `code_snippets`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `code_snippets` (
  `code_id` int NOT NULL AUTO_INCREMENT,
  `language` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `language_version` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `detected_language` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `language_confidence` decimal(5,4) DEFAULT NULL,
  `detection_method` enum('extension','content','header','manual') COLLATE utf8mb4_unicode_ci DEFAULT 'extension',
  `student_name` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `algorithm_name` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `digest` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `inserted_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `actor_id` int DEFAULT NULL,
  `file_path` text COLLATE utf8mb4_unicode_ci,
  `file_name` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_size_bytes` bigint DEFAULT NULL,
  `raw_content` longtext COLLATE utf8mb4_unicode_ci,
  `normalized_content` longtext COLLATE utf8mb4_unicode_ci,
  `submission_batch` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `assignment_id` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` enum('pending','processed','failed','skipped') COLLATE utf8mb4_unicode_ci DEFAULT 'pending',
  `processing_notes` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `algorithm_type` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `problem_name` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`code_id`),
  KEY `fk_snippet_actor` (`actor_id`),
  KEY `idx_snippets_language` (`language`),
  KEY `idx_snippets_language_status` (`language`,`status`),
  KEY `idx_snippets_digest` (`digest`),
  KEY `idx_snippets_assignment` (`assignment_id`),
  KEY `idx_snippets_status` (`status`),
  KEY `idx_snippets_batch_status` (`submission_batch`,`status`,`language`),
  KEY `idx_snippets_created` (`created_at` DESC),
  FULLTEXT KEY `idx_snippets_normalized_fts` (`normalized_content`),
  CONSTRAINT `fk_snippet_actor` FOREIGN KEY (`actor_id`) REFERENCES `actor` (`actor_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_snippet_language` FOREIGN KEY (`language`) REFERENCES `language` (`language_code`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_language_confidence` CHECK (((`language_confidence` is null) or ((`language_confidence` >= 0) and (`language_confidence` <= 1))))
) ENGINE=InnoDB AUTO_INCREMENT=184 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_auto_digest` BEFORE INSERT ON `code_snippets` FOR EACH ROW BEGIN
    IF NEW.raw_content IS NOT NULL AND NEW.digest IS NULL THEN
        SET NEW.digest = SHA2(NEW.raw_content, 256);
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_audit_snippet_insert` AFTER INSERT ON `code_snippets` FOR EACH ROW BEGIN
    INSERT INTO audit_log (table_name, record_id, action, new_values)
    VALUES ('code_snippets', NEW.code_id, 'INSERT', JSON_OBJECT('l', NEW.language, 's', NEW.student_name, 'st', NEW.status));
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_auto_queue` AFTER INSERT ON `code_snippets` FOR EACH ROW BEGIN
    INSERT INTO processing_queue (codesnippets_id, priority, status) VALUES (NEW.code_id, 5, 'queued');
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_auto_digest_update` BEFORE UPDATE ON `code_snippets` FOR EACH ROW BEGIN
    IF NEW.raw_content IS NOT NULL AND (OLD.raw_content IS NULL OR NEW.raw_content != OLD.raw_content) THEN
        SET NEW.digest = SHA2(NEW.raw_content, 256);
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_queue_status_update` AFTER UPDATE ON `code_snippets` FOR EACH ROW BEGIN
    IF NEW.status = 'processed' THEN
        UPDATE processing_queue SET status = 'completed', finished_at = NOW() WHERE codesnippets_id = NEW.code_id AND status IN ('queued', 'processing');
    ELSEIF NEW.status = 'failed' THEN
        UPDATE processing_queue SET status = 'failed', error_message = NEW.processing_notes, finished_at = NOW() WHERE codesnippets_id = NEW.code_id AND status IN ('queued', 'processing');
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
DROP TABLE IF EXISTS `code_snippets_archive`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `code_snippets_archive` (
  `code_id` int NOT NULL,
  `language` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `student_name` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_name` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `assignment_id` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `archived_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `original_created_at` datetime DEFAULT NULL,
  PRIMARY KEY (`code_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `codesnippets_token`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `codesnippets_token` (
  `token_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `token_data` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `token_position` int NOT NULL,
  `token_type` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `token_length` int DEFAULT '1',
  `line_number` int DEFAULT NULL,
  `column_number` int DEFAULT NULL,
  `token_count` int DEFAULT '1',
  `is_stop_word` tinyint(1) DEFAULT '0',
  `token_version` int DEFAULT '1',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`token_id`),
  KEY `idx_tokens_data` (`token_data`(255)),
  KEY `idx_tokens_type` (`token_type`),
  KEY `idx_tokens_position` (`codesnippets_id`,`token_position`),
  KEY `idx_tokens_snippet_type_data` (`codesnippets_id`,`token_type`,`token_data`(100)),
  KEY `idx_tokens_type_new` (`token_type`),
  CONSTRAINT `codesnippets_token_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=9613 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `fingerprint_index`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fingerprint_index` (
  `fingerprint_id` int NOT NULL AUTO_INCREMENT,
  `fingerprint_hash` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `kgram_hashes` json NOT NULL,
  `snippet_ids` json NOT NULL,
  `positions` json DEFAULT NULL,
  `is_base_file` tinyint(1) DEFAULT '0',
  `fingerprint_weight` decimal(5,2) DEFAULT '1.00',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`fingerprint_id`),
  KEY `idx_fingerprint_hash` (`fingerprint_hash`)
) ENGINE=InnoDB AUTO_INCREMENT=5995 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `kgram`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `kgram` (
  `kgram_hash` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `kgram_value` text COLLATE utf8mb4_unicode_ci,
  `kgram_size` int NOT NULL DEFAULT '5',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`kgram_hash`),
  KEY `idx_kgram_hash_size` (`kgram_hash`,`kgram_size`),
  KEY `idx_kgram_size_lookup` (`kgram_size`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `kgram_index`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `kgram_index` (
  `kgram_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `kgram_hash` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `positions` json NOT NULL,
  `token_sequence` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`kgram_id`),
  KEY `codesnippets_id` (`codesnippets_id`),
  KEY `idx_kgram_hash` (`kgram_hash`),
  KEY `idx_kgram_hash_snippet` (`kgram_hash`,`codesnippets_id`),
  CONSTRAINT `fk_kgram_index_hash` FOREIGN KEY (`kgram_hash`) REFERENCES `kgram` (`kgram_hash`) ON DELETE CASCADE,
  CONSTRAINT `kgram_index_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=5995 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `language`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `language` (
  `language_code` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `language_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `language_family` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_active` tinyint(1) DEFAULT '1',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`language_code`),
  KEY `idx_language_family` (`language_family`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `language_profiles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `language_profiles` (
  `profile_id` int NOT NULL AUTO_INCREMENT,
  `language_code` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `case_sensitive` tinyint(1) DEFAULT '1',
  `ignore_whitespace` tinyint(1) DEFAULT '0',
  `comment_style` enum('single_line','multi_line','both','none') COLLATE utf8mb4_unicode_ci DEFAULT 'both',
  `requires_semicolon` tinyint(1) DEFAULT '1',
  `indentation_matters` tinyint(1) DEFAULT '0',
  `normalization_rules` json DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`profile_id`),
  UNIQUE KEY `language_code` (`language_code`),
  CONSTRAINT `fk_profile_language` FOREIGN KEY (`language_code`) REFERENCES `language` (`language_code`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=29 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `matched_segments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `matched_segments` (
  `segment_id` int NOT NULL AUTO_INCREMENT,
  `snippet_first_id` int NOT NULL,
  `snippet_second_id` int NOT NULL,
  `start_line_first` int DEFAULT NULL,
  `end_line_first` int DEFAULT NULL,
  `start_line_second` int DEFAULT NULL,
  `end_line_second` int DEFAULT NULL,
  `start_column_first` int DEFAULT NULL,
  `end_column_first` int DEFAULT NULL,
  `start_column_second` int DEFAULT NULL,
  `end_column_second` int DEFAULT NULL,
  `matched_length` int DEFAULT NULL,
  `match_type` enum('STSC','ILCS','exact','partial','fingerprint') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `similarity_score` decimal(5,4) DEFAULT NULL,
  `segment_order` int DEFAULT NULL,
  `segment_order_secondary` int DEFAULT NULL,
  `is_confirmed` tinyint(1) DEFAULT '0',
  `confirmed_by` int DEFAULT NULL,
  `notes` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`segment_id`),
  KEY `confirmed_by` (`confirmed_by`),
  KEY `idx_matched_pair` (`snippet_first_id`,`snippet_second_id`),
  KEY `idx_matched_second` (`snippet_second_id`),
  KEY `idx_matched_type` (`match_type`),
  KEY `idx_matched_score` (`similarity_score` DESC),
  CONSTRAINT `matched_segments_ibfk_1` FOREIGN KEY (`snippet_first_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `matched_segments_ibfk_2` FOREIGN KEY (`snippet_second_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `matched_segments_ibfk_3` FOREIGN KEY (`confirmed_by`) REFERENCES `actor` (`actor_id`),
  CONSTRAINT `chk_different_snippets` CHECK ((`snippet_first_id` <> `snippet_second_id`)),
  CONSTRAINT `chk_match_score` CHECK (((`similarity_score` is null) or ((`similarity_score` >= 0) and (`similarity_score` <= 1))))
) ENGINE=InnoDB AUTO_INCREMENT=14181 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `ngram_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ngram_data` (
  `ngram_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `ngram_value` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `ngram_size` int NOT NULL,
  `frequency` int NOT NULL DEFAULT '1',
  `word_frequency` decimal(10,4) DEFAULT NULL,
  `positions` json DEFAULT NULL,
  `ngram_hash` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`ngram_id`),
  KEY `idx_ngram_value` (`ngram_value`(255)),
  KEY `idx_ngram_size` (`ngram_size`),
  KEY `idx_ngram_snippet_hash` (`codesnippets_id`,`ngram_hash`),
  CONSTRAINT `ngram_data_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE,
  CONSTRAINT `chk_ngram_size` CHECK ((`ngram_size` >= 1))
) ENGINE=InnoDB AUTO_INCREMENT=5995 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `plagiarism_matches`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `plagiarism_matches` (
  `plagiarism_matches_id` int NOT NULL AUTO_INCREMENT,
  `snippet_first_id` int NOT NULL,
  `snippet_second_id` int NOT NULL,
  `total_tokens_first` int DEFAULT NULL,
  `total_tokens_second` int DEFAULT NULL,
  `similarity_percentage` decimal(5,2) DEFAULT NULL,
  `similarity_first_percentage` decimal(5,2) DEFAULT NULL,
  `similarity_second_percentage` decimal(5,2) DEFAULT NULL,
  `matched_tokens` int DEFAULT NULL,
  `match_methods_used` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `severity_level` enum('low','medium','high','critical') COLLATE utf8mb4_unicode_ci DEFAULT 'medium',
  `is_reviewed` tinyint(1) DEFAULT '0',
  `reviewed_by` int DEFAULT NULL,
  `review_notes` text COLLATE utf8mb4_unicode_ci,
  `compared_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`plagiarism_matches_id`),
  UNIQUE KEY `uq_plag_pair` (`snippet_first_id`,`snippet_second_id`),
  KEY `reviewed_by` (`reviewed_by`),
  KEY `idx_plag_match_second` (`snippet_second_id`),
  KEY `idx_plag_match_severity` (`severity_level`),
  KEY `idx_plag_match_reviewed` (`is_reviewed`),
  KEY `idx_plag_match_percentage` (`similarity_percentage` DESC),
  CONSTRAINT `plagiarism_matches_ibfk_1` FOREIGN KEY (`snippet_first_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `plagiarism_matches_ibfk_2` FOREIGN KEY (`snippet_second_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `plagiarism_matches_ibfk_3` FOREIGN KEY (`reviewed_by`) REFERENCES `actor` (`actor_id`),
  CONSTRAINT `chk_plag_different` CHECK ((`snippet_first_id` <> `snippet_second_id`)),
  CONSTRAINT `chk_plag_first` CHECK (((`similarity_first_percentage` is null) or ((`similarity_first_percentage` >= 0) and (`similarity_first_percentage` <= 100)))),
  CONSTRAINT `chk_plag_percentage` CHECK (((`similarity_percentage` is null) or ((`similarity_percentage` >= 0) and (`similarity_percentage` <= 100)))),
  CONSTRAINT `chk_plag_second` CHECK (((`similarity_second_percentage` is null) or ((`similarity_second_percentage` >= 0) and (`similarity_second_percentage` <= 100))))
) ENGINE=InnoDB AUTO_INCREMENT=1236 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_prevent_self_plag` BEFORE INSERT ON `plagiarism_matches` FOR EACH ROW BEGIN
    IF NEW.snippet_first_id = NEW.snippet_second_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cannot match a snippet with itself';
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_audit_plag_insert` AFTER INSERT ON `plagiarism_matches` FOR EACH ROW BEGIN
    INSERT INTO audit_log (table_name, record_id, action, new_values)
    VALUES ('plagiarism_matches', NEW.plagiarism_matches_id, 'INSERT', JSON_OBJECT('f', NEW.snippet_first_id, 's', NEW.snippet_second_id, 'p', NEW.similarity_percentage));
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
DROP TABLE IF EXISTS `processing_queue`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `processing_queue` (
  `queue_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `priority` int DEFAULT '5',
  `status` enum('queued','processing','completed','failed','retry') COLLATE utf8mb4_unicode_ci DEFAULT 'queued',
  `retry_count` int DEFAULT '0',
  `max_retries` int DEFAULT '3',
  `assigned_to` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `started_at` datetime DEFAULT NULL,
  `finished_at` datetime DEFAULT NULL,
  `error_message` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`queue_id`),
  KEY `codesnippets_id` (`codesnippets_id`),
  KEY `idx_queue_status` (`status`),
  KEY `idx_queue_priority` (`priority` DESC,`created_at`),
  KEY `idx_queue_worker` (`status`,`priority` DESC,`created_at`),
  KEY `idx_queue_created` (`created_at`),
  CONSTRAINT `processing_queue_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE,
  CONSTRAINT `chk_queue_priority` CHECK (((`priority` >= 1) and (`priority` <= 10)))
) ENGINE=InnoDB AUTO_INCREMENT=184 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `similarity_results`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `similarity_results` (
  `result_id` int NOT NULL AUTO_INCREMENT,
  `snippet_first_id` int NOT NULL,
  `snippet_second_id` int NOT NULL,
  `method_type` enum('TF-IDF','N-GRAM','DAMERAU','AST','FINGERPRINT','COMPOSITE','FEATURE_BASED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `sim_score` decimal(5,4) NOT NULL,
  `threshold_passed` tinyint(1) DEFAULT '0',
  `threshold_value` decimal(5,4) DEFAULT NULL,
  `weight_config` json DEFAULT NULL,
  `execution_time_ms` decimal(10,2) DEFAULT NULL,
  `detail_json` json DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`result_id`),
  UNIQUE KEY `uq_sim_pair_method` (`snippet_first_id`,`snippet_second_id`,`method_type`),
  KEY `idx_sim_second` (`snippet_second_id`),
  KEY `idx_sim_score` (`sim_score` DESC),
  KEY `idx_sim_threshold` (`threshold_passed`),
  CONSTRAINT `similarity_results_ibfk_1` FOREIGN KEY (`snippet_first_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `similarity_results_ibfk_2` FOREIGN KEY (`snippet_second_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `chk_result_different` CHECK ((`snippet_first_id` <> `snippet_second_id`)),
  CONSTRAINT `chk_sim_score` CHECK (((`sim_score` >= 0) and (`sim_score` <= 1)))
) ENGINE=InnoDB AUTO_INCREMENT=934 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_validate_threshold` BEFORE INSERT ON `similarity_results` FOR EACH ROW BEGIN
    DECLARE v_threshold DECIMAL(5,4);
    SELECT threshold_value INTO v_threshold FROM threshold_config WHERE method_name = NEW.method_type AND is_active = 1 LIMIT 1;
    IF v_threshold IS NOT NULL THEN
        SET NEW.threshold_passed = (NEW.sim_score >= v_threshold);
        SET NEW.threshold_value = v_threshold;
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_prevent_self_comparison` BEFORE INSERT ON `similarity_results` FOR EACH ROW BEGIN
    IF NEW.snippet_first_id = NEW.snippet_second_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Cannot compare a snippet with itself';
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_validate_threshold_update` BEFORE UPDATE ON `similarity_results` FOR EACH ROW BEGIN
    DECLARE v_threshold DECIMAL(5,4);
    SELECT threshold_value INTO v_threshold FROM threshold_config WHERE method_name = NEW.method_type AND is_active = 1 LIMIT 1;
    IF v_threshold IS NOT NULL THEN
        SET NEW.threshold_passed = (NEW.sim_score >= v_threshold);
        SET NEW.threshold_value = v_threshold;
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
DROP TABLE IF EXISTS `stsc_ilcs_results`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stsc_ilcs_results` (
  `stsc_ilcs_id` int NOT NULL AUTO_INCREMENT,
  `snippet_first_id` int NOT NULL,
  `snippet_second_id` int NOT NULL,
  `algorithm_used` enum('STSC','ILCS') COLLATE utf8mb4_unicode_ci NOT NULL,
  `longest_common_substring` text COLLATE utf8mb4_unicode_ci,
  `lcs_length` int DEFAULT NULL,
  `similarity_score` decimal(5,4) DEFAULT NULL,
  `execution_time_ms` decimal(10,2) DEFAULT NULL,
  `iteration_count` int DEFAULT '1',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`stsc_ilcs_id`),
  UNIQUE KEY `uq_stsc_pair_algo` (`snippet_first_id`,`snippet_second_id`,`algorithm_used`),
  KEY `idx_stsc_second` (`snippet_second_id`),
  CONSTRAINT `stsc_ilcs_results_ibfk_1` FOREIGN KEY (`snippet_first_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `stsc_ilcs_results_ibfk_2` FOREIGN KEY (`snippet_second_id`) REFERENCES `code_snippets` (`code_id`),
  CONSTRAINT `chk_stsc_score` CHECK (((`similarity_score` is null) or ((`similarity_score` >= 0) and (`similarity_score` <= 1))))
) ENGINE=InnoDB AUTO_INCREMENT=1239 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `system_statistics`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `system_statistics` (
  `stat_id` int NOT NULL AUTO_INCREMENT,
  `stat_date` date NOT NULL,
  `stat_key` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `stat_value` bigint DEFAULT '0',
  `stat_detail` json DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`stat_id`),
  UNIQUE KEY `uq_stat` (`stat_date`,`stat_key`),
  KEY `idx_stats_date` (`stat_date` DESC)
) ENGINE=InnoDB AUTO_INCREMENT=70 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `tfidf_vectors`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tfidf_vectors` (
  `tfidf_id` int NOT NULL AUTO_INCREMENT,
  `codesnippets_id` int NOT NULL,
  `term` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `tf` decimal(10,4) NOT NULL,
  `idf` decimal(10,4) NOT NULL,
  `tfidf_score` decimal(10,4) NOT NULL,
  `document_frequency` int NOT NULL DEFAULT '1',
  `total_documents` int NOT NULL,
  `term_type` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`tfidf_id`),
  KEY `idx_tfidf_term` (`term`(255)),
  KEY `idx_tfidf_score` (`tfidf_score` DESC),
  KEY `idx_tfidf_snippet_score` (`codesnippets_id`,`tfidf_score` DESC),
  CONSTRAINT `tfidf_vectors_ibfk_1` FOREIGN KEY (`codesnippets_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE,
  CONSTRAINT `chk_tf` CHECK ((`tf` >= 0)),
  CONSTRAINT `chk_tfidf_score` CHECK ((`tfidf_score` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=17569 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `threshold_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `threshold_config` (
  `config_id` int NOT NULL AUTO_INCREMENT,
  `method_name` enum('TF-IDF','N-GRAM','DAMERAU','AST','FINGERPRINT','COMPOSITE','FEATURE_BASED','OVERALL') COLLATE utf8mb4_unicode_ci NOT NULL,
  `threshold_value` decimal(5,4) NOT NULL,
  `min_threshold` decimal(5,4) DEFAULT NULL,
  `max_threshold` decimal(5,4) DEFAULT NULL,
  `is_active` tinyint(1) DEFAULT '1',
  `description` text COLLATE utf8mb4_unicode_ci,
  `created_by` int DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`config_id`),
  UNIQUE KEY `method_name` (`method_name`),
  KEY `created_by` (`created_by`),
  CONSTRAINT `threshold_config_ibfk_1` FOREIGN KEY (`created_by`) REFERENCES `actor` (`actor_id`),
  CONSTRAINT `chk_threshold_value` CHECK (((`threshold_value` >= 0) and (`threshold_value` <= 1)))
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;

-- ============================================================================
--  BANG BO SUNG v5.3: TIM KIEM MA NGUON TREN INTERNET
--  ---------------------------------------------------------------------------
--  Quan he:
--    internet_search_jobs 1 --- N external_code_matches N --- 1 external_code_sources
--
--  Luu y tuong thich voi schema hien hanh:
--    * code_snippets.code_id          la INT  -> internet_search_jobs.snippet_id INT.
--    * code_snippets.assignment_id    la VARCHAR(100) -> assignment_id VARCHAR(100).
--    * external_code_matches.similarity_score la phan tram (0..100), khac voi
--      similarity_results.sim_score (0..1) cua pipeline noi bo.
-- ============================================================================
DROP TABLE IF EXISTS `internet_search_jobs`;
CREATE TABLE `internet_search_jobs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `snippet_id` int NOT NULL,
  `assignment_id` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` enum('PENDING','RUNNING','COMPLETED','FAILED') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `providers` json DEFAULT NULL,
  `total_queries` int NOT NULL DEFAULT '0',
  `total_results` int NOT NULL DEFAULT '0',
  `started_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `error_message` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_isj_snippet` (`snippet_id`),
  KEY `idx_isj_assignment` (`assignment_id`),
  KEY `idx_isj_status_created` (`status`,`created_at`),
  CONSTRAINT `fk_isj_snippet` FOREIGN KEY (`snippet_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE,
  CONSTRAINT `chk_isj_total_queries` CHECK ((`total_queries` >= 0)),
  CONSTRAINT `chk_isj_total_results` CHECK ((`total_results` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

DROP TABLE IF EXISTS `external_code_sources`;
CREATE TABLE `external_code_sources` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `provider` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `external_id` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `repository_name` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_path` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_url` text COLLATE utf8mb4_unicode_ci,
  `language` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `content_hash` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_excerpt` mediumtext COLLATE utf8mb4_unicode_ci,
  `fetched_at` datetime DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_ecs_provider_external` (`provider`,`external_id`),
  KEY `idx_ecs_provider` (`provider`),
  KEY `idx_ecs_content_hash` (`content_hash`),
  KEY `idx_ecs_language` (`language`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

DROP TABLE IF EXISTS `external_code_matches`;
CREATE TABLE `external_code_matches` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `search_job_id` bigint NOT NULL,
  `source_id` bigint NOT NULL,
  `local_start_line` int DEFAULT NULL,
  `local_end_line` int DEFAULT NULL,
  `source_start_line` int DEFAULT NULL,
  `source_end_line` int DEFAULT NULL,
  `similarity_score` decimal(5,2) NOT NULL,
  `matching_algorithm` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `matched_excerpt` mediumtext COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_ecm_search_job` (`search_job_id`),
  KEY `idx_ecm_source` (`source_id`),
  KEY `idx_ecm_score` (`similarity_score` DESC),
  CONSTRAINT `fk_ecm_search_job` FOREIGN KEY (`search_job_id`) REFERENCES `internet_search_jobs` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_ecm_source` FOREIGN KEY (`source_id`) REFERENCES `external_code_sources` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_ecm_similarity_score` CHECK ((`similarity_score` >= 0) and (`similarity_score` <= 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;
/*!40101 SET character_set_client = @saved_cs_client */;

DROP TABLE IF EXISTS `v_db_health`;
/*!50001 DROP VIEW IF EXISTS `v_db_health`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_db_health` AS SELECT 
 1 AS `metric`,
 1 AS `value`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `v_feature_metrics_full`;
/*!50001 DROP VIEW IF EXISTS `v_feature_metrics_full`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_feature_metrics_full` AS SELECT 
 1 AS `code_id`,
 1 AS `language`,
 1 AS `student_name`,
 1 AS `author_type`,
 1 AS `feature_id`,
 1 AS `codesnippets_id`,
 1 AS `interpolated_string_count`,
 1 AS `statement_count`,
 1 AS `line_count`,
 1 AS `total_lines`,
 1 AS `non_whitespace_lines`,
 1 AS `function_count_feat`,
 1 AS `variable_count_feat`,
 1 AS `parameter_count`,
 1 AS `loop_count_feat`,
 1 AS `conditional_count`,
 1 AS `average_line_length`,
 1 AS `blank_line_ratio`,
 1 AS `namespace_count`,
 1 AS `expression_statement_count`,
 1 AS `function_length_avg`,
 1 AS `function_length_max`,
 1 AS `nesting_depth_avg`,
 1 AS `nesting_depth_max`,
 1 AS `return_statement_count`,
 1 AS `class_count_feat`,
 1 AS `control_structure_count`,
 1 AS `indentation_consistency`,
 1 AS `function_naming_consistency`,
 1 AS `variable_naming_consistency`,
 1 AS `class_naming_consistency`,
 1 AS `constant_naming_consistency`,
 1 AS `comment_ratio`,
 1 AS `comment_count_feat`,
 1 AS `function_name_length_avg`,
 1 AS `variable_name_length_avg`,
 1 AS `whitespace_ratio`,
 1 AS `cyclomatic_complexity_feat`,
 1 AS `avg_cyclomatic_complexity`,
 1 AS `unique_identifier_count`,
 1 AS `feature_version`,
 1 AS `calculation_time_ms`,
 1 AS `created_at`,
 1 AS `updated_at`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `v_human_vs_ai_by_language`;
/*!50001 DROP VIEW IF EXISTS `v_human_vs_ai_by_language`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_human_vs_ai_by_language` AS SELECT 
 1 AS `language`,
 1 AS `actor_type`,
 1 AS `snippet_count`,
 1 AS `avg_complexity`,
 1 AS `avg_naming_consistency`,
 1 AS `avg_comment_ratio`,
 1 AS `avg_unique_identifiers`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `v_ngram_corpus_stats`;
/*!50001 DROP VIEW IF EXISTS `v_ngram_corpus_stats`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_ngram_corpus_stats` AS SELECT 
 1 AS `ngram_short`,
 1 AS `ngram_size`,
 1 AS `total_occurrences`,
 1 AS `document_frequency`,
 1 AS `total_documents`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `v_plagiarism_matches_detail`;
/*!50001 DROP VIEW IF EXISTS `v_plagiarism_matches_detail`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_plagiarism_matches_detail` AS SELECT 
 1 AS `plagiarism_matches_id`,
 1 AS `student_first`,
 1 AS `lang_first`,
 1 AS `student_second`,
 1 AS `lang_second`,
 1 AS `similarity_percentage`,
 1 AS `severity_level`,
 1 AS `is_reviewed`,
 1 AS `method_type`,
 1 AS `method_score`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `v_snippet_overview`;
/*!50001 DROP VIEW IF EXISTS `v_snippet_overview`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_snippet_overview` AS SELECT 
 1 AS `code_id`,
 1 AS `language`,
 1 AS `detected_language`,
 1 AS `language_confidence`,
 1 AS `student_name`,
 1 AS `algorithm_name`,
 1 AS `status`,
 1 AS `inserted_at`,
 1 AS `actor_code`,
 1 AS `author_type`,
 1 AS `token_count`,
 1 AS `function_count_feat`,
 1 AS `loop_count_feat`,
 1 AS `conditional_count`,
 1 AS `cyclomatic_complexity_feat`,
 1 AS `unique_identifier_count`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `v_tfidf_document_stats`;
/*!50001 DROP VIEW IF EXISTS `v_tfidf_document_stats`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `v_tfidf_document_stats` AS SELECT 
 1 AS `term_short`,
 1 AS `document_frequency`,
 1 AS `total_documents`,
 1 AS `idf_value`*/;
SET character_set_client = @saved_cs_client;
/*!50106 SET @save_time_zone= @@TIME_ZONE */ ;
/*!50106 DROP EVENT IF EXISTS `ev_daily_stats` */;
DELIMITER ;;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;;
/*!50003 SET character_set_client  = utf8mb4 */ ;;
/*!50003 SET character_set_results = utf8mb4 */ ;;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;;
/*!50003 SET @saved_time_zone      = @@time_zone */ ;;
/*!50003 SET time_zone             = 'SYSTEM' */ ;;
/*!50106 CREATE*/ /*!50117 DEFINER=`root`@`localhost`*/ /*!50106 EVENT `ev_daily_stats` ON SCHEDULE EVERY 1 DAY STARTS '2026-10-29 23:00:00' ON COMPLETION NOT PRESERVE ENABLE DO BEGIN
    CALL sp_collect_daily_stats();
END */ ;;
/*!50003 SET time_zone             = @saved_time_zone */ ;;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;;
/*!50003 SET character_set_client  = @saved_cs_client */ ;;
/*!50003 SET character_set_results = @saved_cs_results */ ;;
/*!50003 SET collation_connection  = @saved_col_connection */ ;;
/*!50106 DROP EVENT IF EXISTS `ev_reset_stuck_queue` */;;
DELIMITER ;;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;;
/*!50003 SET character_set_client  = utf8mb4 */ ;;
/*!50003 SET character_set_results = utf8mb4 */ ;;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;;
/*!50003 SET @saved_time_zone      = @@time_zone */ ;;
/*!50003 SET time_zone             = 'SYSTEM' */ ;;
/*!50106 CREATE*/ /*!50117 DEFINER=`root`@`localhost`*/ /*!50106 EVENT `ev_reset_stuck_queue` ON SCHEDULE EVERY 10 MINUTE STARTS '2026-10-29 15:24:32' ON COMPLETION NOT PRESERVE ENABLE DO BEGIN
    CALL sp_reset_stuck_queue();
END */ ;;
/*!50003 SET time_zone             = @saved_time_zone */ ;;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;;
/*!50003 SET character_set_client  = @saved_cs_client */ ;;
/*!50003 SET character_set_results = @saved_cs_results */ ;;
/*!50003 SET collation_connection  = @saved_col_connection */ ;;
/*!50106 DROP EVENT IF EXISTS `ev_weekly_archive` */;;
DELIMITER ;;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;;
/*!50003 SET character_set_client  = utf8mb4 */ ;;
/*!50003 SET character_set_results = utf8mb4 */ ;;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;;
/*!50003 SET @saved_time_zone      = @@time_zone */ ;;
/*!50003 SET time_zone             = 'SYSTEM' */ ;;
/*!50106 CREATE*/ /*!50117 DEFINER=`root`@`localhost`*/ /*!50106 EVENT `ev_weekly_archive` ON SCHEDULE EVERY 1 WEEK STARTS '2026-10-31 02:00:00' ON COMPLETION NOT PRESERVE ENABLE DO BEGIN
    CALL sp_archive_old_data();
END */ ;;
/*!50003 SET time_zone             = @saved_time_zone */ ;;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;;
/*!50003 SET character_set_client  = @saved_cs_client */ ;;
/*!50003 SET character_set_results = @saved_cs_results */ ;;
/*!50003 SET collation_connection  = @saved_col_connection */ ;;
DELIMITER ;
/*!50106 SET TIME_ZONE= @save_time_zone */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_avg_function_name_length` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_avg_function_name_length`(p_snippet_id INT) RETURNS decimal(10,2)
    READS SQL DATA
BEGIN
    DECLARE v_avg DECIMAL(10,2);
    SELECT AVG(LENGTH(token_data)) INTO v_avg 
    FROM codesnippets_token 
    WHERE codesnippets_id = p_snippet_id AND token_type = 'function';
    RETURN COALESCE(v_avg, 0);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_calculate_composite_similarity` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_calculate_composite_similarity`(
    p_first_id INT, p_second_id INT,
    p_weight_tfidf DECIMAL(5,2), p_weight_ngram DECIMAL(5,2),
    p_weight_damerau DECIMAL(5,2), p_weight_feature DECIMAL(5,2)
) RETURNS decimal(10,6)
    READS SQL DATA
BEGIN
    DECLARE v_tfidf DECIMAL(10,6) DEFAULT 0;
    DECLARE v_ngram DECIMAL(10,6) DEFAULT 0;
    DECLARE v_damerau DECIMAL(10,6) DEFAULT 0;
    DECLARE v_feature DECIMAL(10,6) DEFAULT 0;
    DECLARE v_composite DECIMAL(10,6);
    
    SELECT 
        MAX(CASE WHEN method_type = 'TF-IDF' THEN sim_score ELSE 0 END),
        MAX(CASE WHEN method_type = 'N-GRAM' THEN sim_score ELSE 0 END),
        MAX(CASE WHEN method_type = 'DAMERAU' THEN sim_score ELSE 0 END)
    INTO v_tfidf, v_ngram, v_damerau
    FROM similarity_results 
    WHERE snippet_first_id = p_first_id 
      AND snippet_second_id = p_second_id
      AND method_type IN ('TF-IDF', 'N-GRAM', 'DAMERAU');
    
    SELECT COALESCE(AVG(similarity_score), 0) INTO v_feature
    FROM feature_similarity
    WHERE snippet_first_id = p_first_id 
      AND snippet_second_id = p_second_id;
    
    SET v_composite = v_tfidf * p_weight_tfidf + v_ngram * p_weight_ngram 
                    + v_damerau * p_weight_damerau + v_feature * p_weight_feature;
    
    INSERT INTO similarity_results (snippet_first_id, snippet_second_id, method_type, sim_score, detail_json)
    VALUES (p_first_id, p_second_id, 'COMPOSITE', v_composite, 
            JSON_OBJECT('tfidf', v_tfidf, 'ngram', v_ngram, 'damerau', v_damerau, 'feature', v_feature))
    ON DUPLICATE KEY UPDATE 
        sim_score = VALUES(sim_score),
        detail_json = VALUES(detail_json);
    
    RETURN v_composite;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_calculate_digest` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_calculate_digest`(p_content LONGTEXT) RETURNS varchar(128) CHARSET utf8mb4 COLLATE utf8mb4_unicode_ci
    DETERMINISTIC
BEGIN
    RETURN SHA2(p_content, 256);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_calculate_tfidf` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_calculate_tfidf`(p_tf DECIMAL(10,4), p_doc_freq INT, p_total_docs INT) RETURNS decimal(10,4)
    DETERMINISTIC
BEGIN
    DECLARE v_idf DECIMAL(10,4);
    DECLARE v_tfidf DECIMAL(10,4);
    IF p_doc_freq = 0 OR p_total_docs = 0 THEN RETURN 0; END IF;
    SET v_idf = LOG((p_total_docs + 1) / (p_doc_freq + 1)) + 1;
    SET v_tfidf = p_tf * v_idf;
    RETURN v_tfidf;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_cosine_similarity_json` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_cosine_similarity_json`(p_vector1 JSON, p_vector2 JSON) RETURNS decimal(10,6)
    DETERMINISTIC
BEGIN
    DECLARE v_dot DECIMAL(20,6) DEFAULT 0;
    DECLARE v_mag1 DECIMAL(20,6) DEFAULT 0;
    DECLARE v_mag2 DECIMAL(20,6) DEFAULT 0;
    DECLARE v_len INT;
    DECLARE i INT DEFAULT 0;
    DECLARE val1 DECIMAL(10,6);
    DECLARE val2 DECIMAL(10,6);
    
    IF p_vector1 IS NULL OR p_vector2 IS NULL THEN RETURN 0; END IF;
    
    SET v_len = JSON_LENGTH(p_vector1);
    IF v_len IS NULL OR v_len = 0 OR v_len != JSON_LENGTH(p_vector2) THEN RETURN 0; END IF;
    
    WHILE i < v_len DO
        SET val1 = JSON_EXTRACT(p_vector1, CONCAT('$[', i, ']'));
        SET val2 = JSON_EXTRACT(p_vector2, CONCAT('$[', i, ']'));
        IF val1 != 0 AND val2 != 0 THEN
            SET v_dot = v_dot + (val1 * val2);
        END IF;
        SET v_mag1 = v_mag1 + POWER(val1, 2);
        SET v_mag2 = v_mag2 + POWER(val2, 2);
        SET i = i + 1;
    END WHILE;
    
    IF v_mag1 = 0 OR v_mag2 = 0 THEN RETURN 0; END IF;
    SET v_mag1 = SQRT(v_mag1);
    SET v_mag2 = SQRT(v_mag2);
    RETURN v_dot / (v_mag1 * v_mag2);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_cosine_similarity_vector` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_cosine_similarity_vector`(p_snippet1 INT, p_snippet2 INT) RETURNS decimal(10,6)
    READS SQL DATA
BEGIN
    DECLARE v_result DECIMAL(10,6) DEFAULT 0;
    
    SELECT 
        SUM(v1.value * v2.value) / 
        (SQRT(SUM(POWER(v1.value, 2))) * SQRT(SUM(POWER(v2.value, 2))))
    INTO v_result
    FROM feature_vectors v1
    JOIN feature_vectors v2 ON v1.dimension = v2.dimension
    WHERE v1.codesnippets_id = p_snippet1 AND v2.codesnippets_id = p_snippet2;
    
    RETURN COALESCE(v_result, 0);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_count_non_whitespace_lines` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_count_non_whitespace_lines`(p_content LONGTEXT) RETURNS int
    DETERMINISTIC
BEGIN
    DECLARE v_total INT;
    DECLARE v_blank INT;
    IF p_content IS NULL OR p_content = '' THEN RETURN 0; END IF;
    SET v_total = (LENGTH(p_content) - LENGTH(REPLACE(p_content, '\n', '')) + 1);
    SET v_blank = (LENGTH(p_content) - LENGTH(REPLACE(REPLACE(p_content, '\n', ''), ' ', '')) - LENGTH(REPLACE(REPLACE(p_content, '\n', ''), '\t', ''))) / 2;
    RETURN v_total - GREATEST(v_blank, 0);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_count_unique_identifiers` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_count_unique_identifiers`(p_snippet_id INT) RETURNS int
    READS SQL DATA
BEGIN
    DECLARE v_count INT;
    SELECT COUNT(DISTINCT token_data) INTO v_count 
    FROM codesnippets_token 
    WHERE codesnippets_id = p_snippet_id AND token_type = 'identifier';
    RETURN COALESCE(v_count, 0);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_count_words` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_count_words`(p_text TEXT) RETURNS int
    DETERMINISTIC
BEGIN
    IF p_text IS NULL OR p_text = '' THEN RETURN 0; END IF;
    RETURN LENGTH(p_text) - LENGTH(REPLACE(p_text, ' ', '')) + 1;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_estimate_cyclomatic` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_estimate_cyclomatic`(p_snippet_id INT) RETURNS int
    READS SQL DATA
BEGIN
    DECLARE v_complexity INT DEFAULT 1;
    DECLARE v_control INT DEFAULT 0;
    
    SELECT COUNT(*) INTO v_control
    FROM codesnippets_token 
    WHERE codesnippets_id = p_snippet_id 
      AND token_type = 'keyword'
      AND token_data IN ('if', 'for', 'while', 'case', 'catch', '&&', '||');
    
    RETURN 1 + v_control;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_generate_execution_id` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_generate_execution_id`() RETURNS varchar(100) CHARSET utf8mb4 COLLATE utf8mb4_unicode_ci
    DETERMINISTIC
BEGIN
    RETURN CONCAT('EXEC-', DATE_FORMAT(NOW(), '%Y%m%d-%H%i%s'), '-', FLOOR(RAND() * 1000));
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `fn_whitespace_ratio` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `fn_whitespace_ratio`(p_content LONGTEXT) RETURNS decimal(5,4)
    DETERMINISTIC
BEGIN
    DECLARE v_total INT;
    DECLARE v_ws INT;
    IF p_content IS NULL OR p_content = '' THEN RETURN 0; END IF;
    SET v_total = LENGTH(p_content);
    SET v_ws = v_total - LENGTH(REPLACE(REPLACE(REPLACE(p_content, ' ', ''), '\t', ''), '\n', ''));
    RETURN v_ws / v_total;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_archive_old_data` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_archive_old_data`()
BEGIN
    DECLARE v_archived INT DEFAULT 0;
    
    INSERT INTO code_snippets_archive 
    (code_id, language, student_name, file_name, assignment_id, status, original_created_at)
    SELECT code_id, language, student_name, file_name, assignment_id, status, created_at
    FROM code_snippets 
    WHERE status = 'processed' AND updated_at < DATE_SUB(NOW(), INTERVAL 1 YEAR);
    
    SET v_archived = ROW_COUNT();
    
    DELETE FROM code_snippets 
    WHERE status = 'processed' AND updated_at < DATE_SUB(NOW(), INTERVAL 1 YEAR);
    
    DELETE FROM processing_queue 
    WHERE status = 'completed' AND finished_at < DATE_SUB(NOW(), INTERVAL 30 DAY);
    
    DELETE FROM audit_log 
    WHERE created_at < DATE_SUB(NOW(), INTERVAL 6 MONTH);
    
    INSERT INTO system_statistics (stat_date, stat_key, stat_value)
    VALUES (CURDATE(), 'archived_snippets', v_archived)
    ON DUPLICATE KEY UPDATE stat_value = VALUES(stat_value);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_check_health` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_check_health`()
BEGIN
    SELECT * FROM v_db_health;
    
    SELECT 
        COUNT(*) AS pending_count,
        CASE 
            WHEN COUNT(*) > 1000 THEN 'CRITICAL'
            WHEN COUNT(*) > 100 THEN 'WARNING'
            ELSE 'OK'
        END AS queue_status
    FROM processing_queue WHERE status = 'queued';
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_collect_daily_stats` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_collect_daily_stats`()
BEGIN
    INSERT INTO system_statistics (stat_date, stat_key, stat_value)
    VALUES 
        (CURDATE(), 'total_snippets', (SELECT COUNT(*) FROM code_snippets)),
        (CURDATE(), 'total_tokens', (SELECT COUNT(*) FROM codesnippets_token)),
        (CURDATE(), 'total_comparisons', (SELECT COUNT(*) FROM similarity_results)),
        (CURDATE(), 'total_plagiarism', (SELECT COUNT(*) FROM plagiarism_matches WHERE similarity_percentage > 75)),
        (CURDATE(), 'total_kgrams', (SELECT COUNT(*) FROM kgram_index)),
        (CURDATE(), 'queue_pending', (SELECT COUNT(*) FROM processing_queue WHERE status = 'queued'))
    ON DUPLICATE KEY UPDATE stat_value = VALUES(stat_value);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `sp_reset_stuck_queue` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_reset_stuck_queue`()
BEGIN
    UPDATE processing_queue 
    SET status = 'queued', assigned_to = NULL, started_at = NULL
    WHERE status = 'processing' 
      AND started_at < DATE_SUB(NOW(), INTERVAL 30 MINUTE);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50001 DROP VIEW IF EXISTS `v_db_health`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_db_health` AS select 'total_snippets' AS `metric`,cast(count(0) as char charset utf8mb4) AS `value` from `code_snippets` union all select 'processed_snippets' AS `processed_snippets`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `code_snippets` where (`code_snippets`.`status` = 'processed') union all select 'pending_snippets' AS `pending_snippets`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `code_snippets` where (`code_snippets`.`status` = 'pending') union all select 'failed_snippets' AS `failed_snippets`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `code_snippets` where (`code_snippets`.`status` = 'failed') union all select 'total_tokens' AS `total_tokens`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `codesnippets_token` union all select 'queue_pending' AS `queue_pending`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `processing_queue` where (`processing_queue`.`status` = 'queued') union all select 'queue_processing' AS `queue_processing`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `processing_queue` where (`processing_queue`.`status` = 'processing') union all select 'queue_failed' AS `queue_failed`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `processing_queue` where (`processing_queue`.`status` = 'failed') union all select 'total_comparisons' AS `total_comparisons`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `similarity_results` union all select 'plagiarism_detected' AS `plagiarism_detected`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `plagiarism_matches` where (`plagiarism_matches`.`similarity_percentage` > 75) union all select 'total_kgrams' AS `total_kgrams`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `kgram_index` union all select 'total_fingerprints' AS `total_fingerprints`,cast(count(0) as char charset utf8mb4) AS `CAST(COUNT(*) AS CHAR)` from `fingerprint_index` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `v_feature_metrics_full`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_feature_metrics_full` AS select `cs`.`code_id` AS `code_id`,`cs`.`language` AS `language`,`cs`.`student_name` AS `student_name`,`a`.`actor_type` AS `author_type`,`fm`.`feature_id` AS `feature_id`,`fm`.`codesnippets_id` AS `codesnippets_id`,`fm`.`interpolated_string_count` AS `interpolated_string_count`,`fm`.`statement_count` AS `statement_count`,`fm`.`line_count` AS `line_count`,`fm`.`total_lines` AS `total_lines`,`fm`.`non_whitespace_lines` AS `non_whitespace_lines`,`fm`.`function_count_feat` AS `function_count_feat`,`fm`.`variable_count_feat` AS `variable_count_feat`,`fm`.`parameter_count` AS `parameter_count`,`fm`.`loop_count_feat` AS `loop_count_feat`,`fm`.`conditional_count` AS `conditional_count`,`fm`.`average_line_length` AS `average_line_length`,`fm`.`blank_line_ratio` AS `blank_line_ratio`,`fm`.`namespace_count` AS `namespace_count`,`fm`.`expression_statement_count` AS `expression_statement_count`,`fm`.`function_length_avg` AS `function_length_avg`,`fm`.`function_length_max` AS `function_length_max`,`fm`.`nesting_depth_avg` AS `nesting_depth_avg`,`fm`.`nesting_depth_max` AS `nesting_depth_max`,`fm`.`return_statement_count` AS `return_statement_count`,`fm`.`class_count_feat` AS `class_count_feat`,`fm`.`control_structure_count` AS `control_structure_count`,`fm`.`indentation_consistency` AS `indentation_consistency`,`fm`.`function_naming_consistency` AS `function_naming_consistency`,`fm`.`variable_naming_consistency` AS `variable_naming_consistency`,`fm`.`class_naming_consistency` AS `class_naming_consistency`,`fm`.`constant_naming_consistency` AS `constant_naming_consistency`,`fm`.`comment_ratio` AS `comment_ratio`,`fm`.`comment_count_feat` AS `comment_count_feat`,`fm`.`function_name_length_avg` AS `function_name_length_avg`,`fm`.`variable_name_length_avg` AS `variable_name_length_avg`,`fm`.`whitespace_ratio` AS `whitespace_ratio`,`fm`.`cyclomatic_complexity_feat` AS `cyclomatic_complexity_feat`,`fm`.`avg_cyclomatic_complexity` AS `avg_cyclomatic_complexity`,`fm`.`unique_identifier_count` AS `unique_identifier_count`,`fm`.`feature_version` AS `feature_version`,`fm`.`calculation_time_ms` AS `calculation_time_ms`,`fm`.`created_at` AS `created_at`,`fm`.`updated_at` AS `updated_at` from ((`code_feature_metrics` `fm` join `code_snippets` `cs` on((`fm`.`codesnippets_id` = `cs`.`code_id`))) left join `actor` `a` on((`cs`.`actor_id` = `a`.`actor_id`))) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `v_human_vs_ai_by_language`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_human_vs_ai_by_language` AS select `cs`.`language` AS `language`,`a`.`actor_type` AS `actor_type`,count(distinct `cs`.`code_id`) AS `snippet_count`,avg(`fm`.`cyclomatic_complexity_feat`) AS `avg_complexity`,avg(`fm`.`function_naming_consistency`) AS `avg_naming_consistency`,avg(`fm`.`comment_ratio`) AS `avg_comment_ratio`,avg(`fm`.`unique_identifier_count`) AS `avg_unique_identifiers` from ((`code_snippets` `cs` join `actor` `a` on((`cs`.`actor_id` = `a`.`actor_id`))) left join `code_feature_metrics` `fm` on((`cs`.`code_id` = `fm`.`codesnippets_id`))) group by `cs`.`language`,`a`.`actor_type` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `v_ngram_corpus_stats`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_ngram_corpus_stats` AS select left(`ngram_data`.`ngram_value`,255) AS `ngram_short`,`ngram_data`.`ngram_size` AS `ngram_size`,sum(`ngram_data`.`frequency`) AS `total_occurrences`,count(distinct `ngram_data`.`codesnippets_id`) AS `document_frequency`,(select count(distinct `ngram_data`.`codesnippets_id`) from `ngram_data`) AS `total_documents` from `ngram_data` group by left(`ngram_data`.`ngram_value`,255),`ngram_data`.`ngram_size` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `v_plagiarism_matches_detail`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_plagiarism_matches_detail` AS select `pm`.`plagiarism_matches_id` AS `plagiarism_matches_id`,`cs1`.`student_name` AS `student_first`,`cs1`.`language` AS `lang_first`,`cs2`.`student_name` AS `student_second`,`cs2`.`language` AS `lang_second`,`pm`.`similarity_percentage` AS `similarity_percentage`,`pm`.`severity_level` AS `severity_level`,`pm`.`is_reviewed` AS `is_reviewed`,`sr`.`method_type` AS `method_type`,`sr`.`sim_score` AS `method_score` from (((`plagiarism_matches` `pm` join `code_snippets` `cs1` on((`pm`.`snippet_first_id` = `cs1`.`code_id`))) join `code_snippets` `cs2` on((`pm`.`snippet_second_id` = `cs2`.`code_id`))) left join `similarity_results` `sr` on(((`sr`.`snippet_first_id` = `pm`.`snippet_first_id`) and (`sr`.`snippet_second_id` = `pm`.`snippet_second_id`)))) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `v_snippet_overview`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_snippet_overview` AS select `cs`.`code_id` AS `code_id`,`cs`.`language` AS `language`,`cs`.`detected_language` AS `detected_language`,`cs`.`language_confidence` AS `language_confidence`,`cs`.`student_name` AS `student_name`,`cs`.`algorithm_name` AS `algorithm_name`,`cs`.`status` AS `status`,`cs`.`inserted_at` AS `inserted_at`,`a`.`actor_code` AS `actor_code`,`a`.`actor_type` AS `author_type`,count(distinct `ct`.`token_id`) AS `token_count`,`fm`.`function_count_feat` AS `function_count_feat`,`fm`.`loop_count_feat` AS `loop_count_feat`,`fm`.`conditional_count` AS `conditional_count`,`fm`.`cyclomatic_complexity_feat` AS `cyclomatic_complexity_feat`,`fm`.`unique_identifier_count` AS `unique_identifier_count` from (((`code_snippets` `cs` left join `actor` `a` on((`cs`.`actor_id` = `a`.`actor_id`))) left join `codesnippets_token` `ct` on((`cs`.`code_id` = `ct`.`codesnippets_id`))) left join `code_feature_metrics` `fm` on((`cs`.`code_id` = `fm`.`codesnippets_id`))) group by `cs`.`code_id`,`cs`.`language`,`cs`.`detected_language`,`cs`.`language_confidence`,`cs`.`student_name`,`cs`.`algorithm_name`,`cs`.`status`,`cs`.`inserted_at`,`a`.`actor_code`,`a`.`actor_type`,`fm`.`function_count_feat`,`fm`.`loop_count_feat`,`fm`.`conditional_count`,`fm`.`cyclomatic_complexity_feat`,`fm`.`unique_identifier_count` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `v_tfidf_document_stats`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `v_tfidf_document_stats` AS select left(`tfidf_vectors`.`term`,255) AS `term_short`,count(distinct `tfidf_vectors`.`codesnippets_id`) AS `document_frequency`,(select count(distinct `tfidf_vectors`.`codesnippets_id`) from `tfidf_vectors`) AS `total_documents`,(log((((select count(distinct `tfidf_vectors`.`codesnippets_id`) from `tfidf_vectors`) + 1) / (count(distinct `tfidf_vectors`.`codesnippets_id`) + 1))) + 1) AS `idf_value` from `tfidf_vectors` group by left(`tfidf_vectors`.`term`,255) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;


-- ============================================================================
--  PHAN 7. DML - DU LIEU MAU (REFERENCE / CONFIG DATA)
--  Gom: language (danh muc ngon ngu), language_profiles (cau hinh lexer/parser),
--       threshold_config (nguong xac nhan dao van theo tung phuong phap)
-- ============================================================================

/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

LOCK TABLES `language` WRITE;
/*!40000 ALTER TABLE `language` DISABLE KEYS */;
INSERT INTO `language` (`language_code`, `language_name`, `language_family`, `is_active`, `created_at`) VALUES ('c','C','C/C++',1,'2026-11-10 11:16:08'),('cpp','C++','C/C++',1,'2026-11-10 11:16:08'),('csharp','C#','.NET',1,'2026-11-10 11:16:08'),('go','Go','Go',1,'2026-11-10 11:16:08'),('java','Java','JVM',1,'2026-11-10 11:16:08'),('javascript','JavaScript','ECMAScript',1,'2026-11-10 11:16:08'),('kotlin','Kotlin','JVM',1,'2026-11-10 11:16:08'),('php','PHP','PHP',1,'2026-11-10 11:16:08'),('python','Python','Python',1,'2026-11-10 11:16:08'),('ruby','Ruby','Ruby',1,'2026-11-10 11:16:08'),('rust','Rust','Rust',1,'2026-11-10 11:16:08'),('scala','Scala','JVM',1,'2026-11-10 11:16:08'),('swift','Swift','Swift',1,'2026-11-10 11:16:08'),('typescript','TypeScript','ECMAScript',1,'2026-11-10 11:16:08');
/*!40000 ALTER TABLE `language` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `language_profiles` WRITE;
/*!40000 ALTER TABLE `language_profiles` DISABLE KEYS */;
INSERT INTO `language_profiles` (`profile_id`, `language_code`, `case_sensitive`, `ignore_whitespace`, `comment_style`, `requires_semicolon`, `indentation_matters`, `normalization_rules`, `created_at`, `updated_at`) VALUES (1,'c',1,0,'both',1,0,'{\"normalize_typedefs\": true, \"remove_preprocessors\": true}','2026-10-29 15:24:32','2026-10-29 15:24:32'),(2,'cpp',1,0,'both',1,0,'{\"remove_namespaces\": false, \"normalize_templates\": true}','2026-10-29 15:24:32','2026-10-29 15:24:32'),(3,'java',1,0,'both',1,0,'{\"remove_imports\": true, \"remove_packages\": true}','2026-10-29 15:24:32','2026-10-29 15:24:32'),(4,'python',1,0,'both',0,1,'{\"remove_comments\": true, \"normalize_indentation\": true}','2026-10-29 15:24:32','2026-10-29 15:24:32'),(5,'javascript',1,0,'both',1,0,'{\"remove_imports\": true}','2026-11-10 10:52:00','2026-11-10 10:52:00'),(6,'typescript',1,0,'both',1,0,'{\"remove_imports\": true}','2026-11-10 10:52:00','2026-11-10 10:52:00'),(7,'go',1,0,'both',0,0,'{\"remove_imports\": true}','2026-11-10 10:52:00','2026-11-10 10:52:00'),(8,'rust',1,0,'both',1,0,'{\"remove_use\": true}','2026-11-10 10:52:00','2026-11-10 10:52:00'),(9,'csharp',1,0,'both',1,0,'{\"remove_usings\": true, \"normalize_namespaces\": true}','2026-11-10 12:21:40','2026-11-10 12:21:40'),(10,'kotlin',1,0,'both',1,0,'{\"remove_imports\": true}','2026-11-10 12:21:40','2026-11-10 12:21:40'),(11,'php',1,0,'both',1,0,'{\"remove_tags\": true, \"remove_includes\": true}','2026-11-10 12:21:40','2026-11-10 12:21:40'),(12,'ruby',1,0,'both',0,0,'{\"remove_require\": true}','2026-11-10 12:21:40','2026-11-10 12:21:40'),(13,'scala',1,0,'both',1,0,'{\"remove_imports\": true}','2026-11-10 12:21:40','2026-11-10 12:21:40'),(14,'swift',1,0,'both',1,0,'{\"remove_imports\": true}','2026-11-10 12:21:40','2026-11-10 12:21:40');
/*!40000 ALTER TABLE `language_profiles` ENABLE KEYS */;
UNLOCK TABLES;

LOCK TABLES `threshold_config` WRITE;
/*!40000 ALTER TABLE `threshold_config` DISABLE KEYS */;
INSERT INTO `threshold_config` (`config_id`, `method_name`, `threshold_value`, `min_threshold`, `max_threshold`, `is_active`, `description`, `created_by`, `created_at`, `updated_at`) VALUES (1,'TF-IDF',0.7500,0.5000,0.9500,1,'Ng╞░ß╗íng TF-IDF',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30'),(2,'N-GRAM',0.7000,0.5000,0.9500,1,'Ng╞░ß╗íng N-gram',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30'),(3,'DAMERAU',0.8000,0.6000,0.9500,1,'Ng╞░ß╗íng Damerau-Levenshtein',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30'),(4,'AST',0.7500,0.5000,0.9500,1,'Ng╞░ß╗íng AST',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30'),(5,'FINGERPRINT',0.7000,0.5000,0.9500,1,'Ng╞░ß╗íng fingerprint',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30'),(6,'FEATURE_BASED',0.7500,0.5000,0.9500,1,'Ng╞░ß╗íng feature-based similarity',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30'),(7,'COMPOSITE',0.7500,0.5000,0.9500,1,'Ng╞░ß╗íng tß╗òng hß╗úp',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30'),(8,'OVERALL',0.7500,0.5000,0.9500,1,'Ng╞░ß╗íng tß╗òng thß╗â',NULL,'2026-11-10 12:33:30','2026-11-10 12:33:30');
/*!40000 ALTER TABLE `threshold_config` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;



-- ============================================================================
--  PHAN 8. KIEM TRA SAU CAI DAT
-- ============================================================================
SET FOREIGN_KEY_CHECKS = 1;
SET UNIQUE_CHECKS = 1;

-- Bat event scheduler (can quyen SYSTEM_VARIABLES_ADMIN / SUPER)
-- Neu CSDL khong cho phep, co the bo qua dong duoi va bat bang tay.
SET GLOBAL event_scheduler = ON;

SELECT 'tables' AS object_type, COUNT(*) AS total
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_SCHEMA = 'code_plagiarism_db' AND TABLE_TYPE = 'BASE TABLE'
UNION ALL
SELECT 'views', COUNT(*) FROM INFORMATION_SCHEMA.VIEWS
WHERE TABLE_SCHEMA = 'code_plagiarism_db'
UNION ALL
SELECT 'functions', COUNT(*) FROM INFORMATION_SCHEMA.ROUTINES
WHERE ROUTINE_SCHEMA = 'code_plagiarism_db' AND ROUTINE_TYPE = 'FUNCTION'
UNION ALL
SELECT 'procedures', COUNT(*) FROM INFORMATION_SCHEMA.ROUTINES
WHERE ROUTINE_SCHEMA = 'code_plagiarism_db' AND ROUTINE_TYPE = 'PROCEDURE'
UNION ALL
SELECT 'triggers', COUNT(*) FROM INFORMATION_SCHEMA.TRIGGERS
WHERE TRIGGER_SCHEMA = 'code_plagiarism_db'
UNION ALL
SELECT 'events', COUNT(*) FROM INFORMATION_SCHEMA.EVENTS
WHERE EVENT_SCHEMA = 'code_plagiarism_db'
UNION ALL
SELECT 'language rows', COUNT(*) FROM `code_plagiarism_db`.`language`
UNION ALL
SELECT 'language_profiles rows', COUNT(*) FROM `code_plagiarism_db`.`language_profiles`
UNION ALL
SELECT 'threshold_config rows', COUNT(*) FROM `code_plagiarism_db`.`threshold_config`;

-- ============================================================================
--  PHAN 9. NANG CAP v5.1 -> v5.2 (IDEMPOTENT - CHI THEM, GIU DU LIEU)
--  ---------------------------------------------------------------------------
--  Dung phan nay khi CSDL dang chay va can nang cap ma KHONG mat du lieu.
--  Chay lai nhieu lan duoc: moi thay doi deu kiem tra information_schema
--  truoc khi thuc hien. Neu vua chay PHAN 1..8 (tao moi hoan toan) thi phan
--  nay khong lam gi them.
-- ============================================================================
USE `code_plagiarism_db`;
SET NAMES utf8mb4;

-- ----------------------------------------------------------------------------
-- 9.1. Them cot moi (chi them neu chua ton tai)
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS `sp_v52_add_column`;
DELIMITER ;;
CREATE PROCEDURE `sp_v52_add_column`(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = p_column) = 0 THEN
        SET @v52_ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE v52_stmt FROM @v52_ddl;
        EXECUTE v52_stmt;
        DEALLOCATE PREPARE v52_stmt;
    END IF;
END ;;
DELIMITER ;

-- 9.1.1. code_snippets: 2 truong luu ket qua nhan dien thuat toan
CALL `sp_v52_add_column`('code_snippets', 'algorithm_type',
    'varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL');
CALL `sp_v52_add_column`('code_snippets', 'problem_name',
    'varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL');

-- 9.1.2. code_feature_metrics: 15 dac trung lexical/stylometric (v1.1.0)
CALL `sp_v52_add_column`('code_feature_metrics', 'average_token_length',    'decimal(8,2) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'comment_word_density',    'decimal(8,4) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'doc_comment_ratio',       'decimal(5,4) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'function_length_std_dev', 'decimal(10,2) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'identifier_entropy',      'decimal(8,4) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'indentation_variance',    'decimal(10,4) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'inline_comment_ratio',    'decimal(5,4) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'io_statement_count',      'int DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'line_length_std_dev',     'decimal(10,2) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'magic_number_ratio',      'decimal(5,4) DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'max_line_length',         'int DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'modern_cpp_feature_count','int DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'range_for_count',         'int DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'token_count',             'int DEFAULT NULL');
CALL `sp_v52_add_column`('code_feature_metrics', 'unique_token_ratio',      'decimal(5,4) DEFAULT NULL');

DROP PROCEDURE IF EXISTS `sp_v52_add_column`;

-- ----------------------------------------------------------------------------
-- 9.2. actor.actor_type: bo sung nhan 'unknown' + default 'unknown'
--      (default cu 'human' la nguon goc gan sai nhan cho file AI)
-- ----------------------------------------------------------------------------
ALTER TABLE `actor`
    MODIFY COLUMN `actor_type` ENUM('human','ai','unknown')
    COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'unknown';

-- ----------------------------------------------------------------------------
-- 9.3. Index phuc vu truy van ban ghi moi nhat / upsert 1 ban ghi moi snippet
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS `sp_v52_add_index`;
DELIMITER ;;
CREATE PROCEDURE `sp_v52_add_index`()
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'code_origin_classification'
          AND index_name = 'idx_origin_snippet_created') = 0 THEN
        SET @v52_ddl = 'CREATE INDEX `idx_origin_snippet_created` '
                     'ON `code_origin_classification` '
                     '(`codesnippets_id`, `created_at` DESC, `classification_id` DESC)';
        PREPARE v52_stmt FROM @v52_ddl;
        EXECUTE v52_stmt;
        DEALLOCATE PREPARE v52_stmt;
    END IF;
END ;;
DELIMITER ;
CALL `sp_v52_add_index`();
DROP PROCEDURE IF EXISTS `sp_v52_add_index`;

-- ----------------------------------------------------------------------------
-- 9.4. Bang analysis_jobs (job phan tich bat dong bo)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `analysis_jobs` (
  `job_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `assignment_id` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `attempts` int DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `error_message` text COLLATE utf8mb4_unicode_ci,
  `finished_at` datetime(6) DEFAULT NULL,
  `result_json` longtext COLLATE utf8mb4_unicode_ci,
  `started_at` datetime(6) DEFAULT NULL,
  `status` enum('COMPLETED','FAILED','QUEUED','RUNNING') COLLATE utf8mb4_unicode_ci NOT NULL,
  `threshold_value` double DEFAULT NULL,
  `job_type` enum('AST','SIMILARITY','TOKEN_CLONE') COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`job_id`),
  KEY `idx_analysis_job_status` (`status`,`created_at`),
  KEY `idx_analysis_job_assignment` (`assignment_id`),
  KEY `idx_analysis_job_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 9.5. DML nang cap du lieu
-- ----------------------------------------------------------------------------
-- 9.5.1. Gan nhan lai actor theo quy uoc ten file (chi anh huong file khop).
--        AI_*  -> ai
--        SV_*  -> human
--        Co the comment khoi nay neu khong dung quy uoc dat ten nay.
--        Chi xet TEN FILE (bo phan duong dan), ho tro ca '/' va '\'.
UPDATE `actor` a
JOIN `code_snippets` s ON s.actor_id = a.actor_id
SET a.actor_type = 'ai'
WHERE SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'AI\_%'
  AND a.actor_type <> 'ai';

UPDATE `actor` a
JOIN `code_snippets` s ON s.actor_id = a.actor_id
SET a.actor_type = 'human'
WHERE SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'SV\_%'
  AND a.actor_type <> 'human';

-- 9.5.2. Don ban ghi classification trung: giu ban ghi moi nhat moi snippet.
DELETE c1 FROM `code_origin_classification` c1
JOIN `code_origin_classification` c2
  ON c1.codesnippets_id = c2.codesnippets_id
 AND c1.classification_id < c2.classification_id;

-- 9.5.3. Danh dau metrics da duoc tinh lai bang bo feature v1.1.0-lexical.
--        Chi cap nhat ban ghi da co du lieu cua bo feature moi (khong NULL).
UPDATE `code_feature_metrics`
SET `feature_version` = '1.1.0-lexical'
WHERE `feature_version` = '1.0.0-winnowing'
  AND (`token_count` IS NOT NULL OR `identifier_entropy` IS NOT NULL);

-- ----------------------------------------------------------------------------
-- 9.6. Kiem tra ket qua nang cap
-- ----------------------------------------------------------------------------
SELECT 'v5.2 columns' AS check_item, COUNT(*) AS total
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND ((table_name = 'code_snippets'
        AND column_name IN ('algorithm_type','problem_name'))
    OR (table_name = 'code_feature_metrics'
        AND column_name IN ('average_token_length','comment_word_density','doc_comment_ratio',
                            'function_length_std_dev','identifier_entropy','indentation_variance',
                            'inline_comment_ratio','io_statement_count','line_length_std_dev',
                            'magic_number_ratio','max_line_length','modern_cpp_feature_count',
                            'range_for_count','token_count','unique_token_ratio')))
UNION ALL
SELECT 'analysis_jobs exists', COUNT(*)
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'analysis_jobs'
UNION ALL
SELECT 'idx_origin_snippet_created', COUNT(DISTINCT index_name)
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND table_name = 'code_origin_classification'
  AND index_name = 'idx_origin_snippet_created'
UNION ALL
SELECT 'duplicate classifications', COUNT(*)
FROM (SELECT codesnippets_id FROM `code_origin_classification`
      GROUP BY codesnippets_id HAVING COUNT(*) > 1) d;
-- 0. Tắt safe update mode cho session
SET SQL_SAFE_UPDATES = 0;

-- 1. Gán AI cho file bắt đầu bằng AI_ (hoặc gpt/claude/gemini/copilot/llm_)
UPDATE `actor` a
    JOIN `code_snippets` s ON s.actor_id = a.actor_id
    SET a.actor_type = 'ai'
WHERE (
    SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'AI\_%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'gpt%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'claude%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'gemini%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'copilot%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'llm\_%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE '%\_ai'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE '%-ai'
    )
  AND a.actor_type <> 'ai';

-- 2. Gán human cho file sinh viên
UPDATE `actor` a
    JOIN `code_snippets` s ON s.actor_id = a.actor_id
    SET a.actor_type = 'human'
WHERE (
    SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'SV\_%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'SV-%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'human\_%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'human-%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'student\_%'
   OR SUBSTRING_INDEX(SUBSTRING_INDEX(s.file_name, '/', -1), '\\', -1) LIKE 'student-%'
    )
  AND a.actor_type <> 'human';

-- 3. Kiểm tra phân bố actor_type
SELECT a.actor_type, COUNT(*) AS so_luong
FROM actor a
GROUP BY a.actor_type;

-- 4. Kiểm tra theo assignment (thay EXAM_TRAIN_2026 bằng assignment của bạn)
SELECT s.assignment_id, a.actor_type, COUNT(*) AS so_luong
FROM code_snippets s
         JOIN actor a ON a.actor_id = s.actor_id
GROUP BY s.assignment_id, a.actor_type
ORDER BY s.assignment_id, a.actor_type;

-- 5. Kiểm tra snippet chưa có actor (actor_id NULL)
SELECT COUNT(*) AS snippet_khong_co_actor
FROM code_snippets
WHERE actor_id IS NULL;

-- 6. Bật lại safe mode (tùy chọn)
SET SQL_SAFE_UPDATES = 1;

-- ============================================================================
--  PHAN 10. NANG CAP v5.2 -> v5.3 (IDEMPOTENT - CHI THEM, GIU DU LIEU)
--  ---------------------------------------------------------------------------
--  Dung phan nay khi CSDL dang chay v5.2 va can them 3 bang tim kiem Internet
--  ma KHONG mat du lieu. Chay lai nhieu lan duoc nho CREATE TABLE IF NOT EXISTS.
--  Neu vua chay PHAN 1..8 (tao moi hoan toan) thi phan nay khong lam gi them.
-- ============================================================================
USE `code_plagiarism_db`;
SET NAMES utf8mb4;

-- ----------------------------------------------------------------------------
-- 10.1. Bang internet_search_jobs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `internet_search_jobs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `snippet_id` int NOT NULL,
  `assignment_id` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` enum('PENDING','RUNNING','COMPLETED','FAILED') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `providers` json DEFAULT NULL,
  `total_queries` int NOT NULL DEFAULT '0',
  `total_results` int NOT NULL DEFAULT '0',
  `started_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `error_message` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_isj_snippet` (`snippet_id`),
  KEY `idx_isj_assignment` (`assignment_id`),
  KEY `idx_isj_status_created` (`status`,`created_at`),
  CONSTRAINT `fk_isj_snippet` FOREIGN KEY (`snippet_id`) REFERENCES `code_snippets` (`code_id`) ON DELETE CASCADE,
  CONSTRAINT `chk_isj_total_queries` CHECK ((`total_queries` >= 0)),
  CONSTRAINT `chk_isj_total_results` CHECK ((`total_results` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

-- ----------------------------------------------------------------------------
-- 10.2. Bang external_code_sources
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `external_code_sources` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `provider` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `external_id` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `repository_name` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_path` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_url` text COLLATE utf8mb4_unicode_ci,
  `language` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `content_hash` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_excerpt` mediumtext COLLATE utf8mb4_unicode_ci,
  `fetched_at` datetime DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_ecs_provider_external` (`provider`,`external_id`),
  KEY `idx_ecs_provider` (`provider`),
  KEY `idx_ecs_content_hash` (`content_hash`),
  KEY `idx_ecs_language` (`language`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

-- ----------------------------------------------------------------------------
-- 10.3. Bang external_code_matches
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `external_code_matches` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `search_job_id` bigint NOT NULL,
  `source_id` bigint NOT NULL,
  `local_start_line` int DEFAULT NULL,
  `local_end_line` int DEFAULT NULL,
  `source_start_line` int DEFAULT NULL,
  `source_end_line` int DEFAULT NULL,
  `similarity_score` decimal(5,2) NOT NULL,
  `matching_algorithm` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `matched_excerpt` mediumtext COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_ecm_search_job` (`search_job_id`),
  KEY `idx_ecm_source` (`source_id`),
  KEY `idx_ecm_score` (`similarity_score` DESC),
  CONSTRAINT `fk_ecm_search_job` FOREIGN KEY (`search_job_id`) REFERENCES `internet_search_jobs` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_ecm_source` FOREIGN KEY (`source_id`) REFERENCES `external_code_sources` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `chk_ecm_similarity_score` CHECK ((`similarity_score` >= 0) and (`similarity_score` <= 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC;

-- ----------------------------------------------------------------------------
-- 10.4. DML nang cap
--      Khong co du lieu mau bat buoc cho 3 bang moi. Du lieu duoc sinh luc
--      chay tinh nang tim kiem Internet. Neu can kiem tra FK truoc khi chay,
--      xem truy van o muc 10.5.
-- ----------------------------------------------------------------------------
-- Vi du tao mot job thu cong (bat comment khi can):
-- INSERT INTO `internet_search_jobs`
--     (`snippet_id`, `assignment_id`, `status`, `providers`, `total_queries`, `total_results`)
-- VALUES
--     (1, 'EXAM_2026', 'PENDING', JSON_ARRAY('GITHUB','GITLAB','STACKOVERFLOW'), 0, 0);

-- ----------------------------------------------------------------------------
-- 10.5. Kiem tra ket qua nang cap
-- ----------------------------------------------------------------------------
SELECT 'v5.3 tables' AS check_item, COUNT(*) AS total
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('internet_search_jobs','external_code_sources','external_code_matches')
UNION ALL
SELECT 'internet_search_jobs rows', COUNT(*) FROM `internet_search_jobs`
UNION ALL
SELECT 'external_code_sources rows', COUNT(*) FROM `external_code_sources`
UNION ALL
SELECT 'external_code_matches rows', COUNT(*) FROM `external_code_matches`;

-- ============================================================================
--  KET THUC SCRIPT - schema_complete_v5.3_final.sql
-- ============================================================================