-- =====================================================================
-- Relabel actor_type cho assignment ASSIGNMENT_1794416407859
--
-- Boi canh: 100 file duoc upload voi cung mot nhan (human), gom:
--   50 file AI_*.cpp  -> phai la 'ai'
--   50 file SV_*.cpp  -> phai la 'human'
--
-- Luu y: bang actor KHONG con cot code_id. Lien ket dung la
--   code_snippets.actor_id = actor.actor_id
-- va moi snippet tro toi actor cua chinh no.
--
-- Script idempotent: chay lai nhieu lan khong doi ket qua.
-- =====================================================================

-- 1) File AI_*.cpp -> ai
UPDATE actor a
JOIN code_snippets cs ON cs.actor_id = a.actor_id
SET a.actor_type = 'ai'
WHERE cs.assignment_id = 'ASSIGNMENT_1794416407859'
  AND SUBSTRING_INDEX(REPLACE(cs.file_name, '\\', '/'), '/', -1) LIKE 'AI\_%'
  AND a.actor_type <> 'ai';

-- 2) File SV_*.cpp -> human
UPDATE actor a
JOIN code_snippets cs ON cs.actor_id = a.actor_id
SET a.actor_type = 'human'
WHERE cs.assignment_id = 'ASSIGNMENT_1794416407859'
  AND SUBSTRING_INDEX(REPLACE(cs.file_name, '\\', '/'), '/', -1) LIKE 'SV\_%'
  AND a.actor_type <> 'human';

-- 3) Bao dam khong con nhan unknown tren assignment nay (chi khi ten file
--    khop mot trong hai pattern; file la khong biet se giu nguyen unknown).
UPDATE actor a
JOIN code_snippets cs ON cs.actor_id = a.actor_id
SET a.actor_type = 'unknown'
WHERE cs.assignment_id = 'ASSIGNMENT_1794416407859'
  AND a.actor_type IS NULL;

-- =====================================================================
-- VERIFY: ky vong ai=50, human=50
-- =====================================================================
SELECT
    a.actor_type,
    COUNT(*) AS snippet_count
FROM code_snippets cs
JOIN actor a ON a.actor_id = cs.actor_id
WHERE cs.assignment_id = 'ASSIGNMENT_1794416407859'
GROUP BY a.actor_type
ORDER BY a.actor_type;

-- Danh sach file theo nhan (de doi chieu thu cong)
SELECT
    cs.code_id,
    SUBSTRING_INDEX(REPLACE(cs.file_name, '\\', '/'), '/', -1) AS file_name,
    a.actor_type
FROM code_snippets cs
JOIN actor a ON a.actor_id = cs.actor_id
WHERE cs.assignment_id = 'ASSIGNMENT_1794416407859'
ORDER BY a.actor_type, cs.code_id;
