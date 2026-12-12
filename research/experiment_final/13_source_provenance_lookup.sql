-- Read-only lookup for current codeIds absent from the 2026-11-19 dataset snapshot.
-- Filename prefixes are indicators only, not definitive model provenance.
SELECT
    s.code_id,
    s.assignment_id,
    s.file_name,
    a.actor_type,
    a.actor_code,
    CASE
        WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'gpt%' THEN 'GPT_filename_prefix'
        WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'claude%' THEN 'Claude_filename_prefix'
        WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'gemini%' THEN 'Gemini_filename_prefix'
        WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'copilot%' THEN 'Copilot_filename_prefix'
        WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'ai!_%' ESCAPE '!' THEN 'AI_unspecified_filename_prefix'
        WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'sv!_%' ESCAPE '!' THEN 'Student_filename_prefix'
        ELSE 'Unclassified_filename'
    END AS inferred_source
FROM code_snippets s
LEFT JOIN actor a ON a.actor_id = s.actor_id
WHERE s.code_id IN (234,235,236,237,238,239,240,241,242,243,244,245,246,247,248,249,250,251,252,253,254,255,256,257,258,259,260,261,262,263,264,265,266,267,268,269,270,271,272,273,274,275,276,277,278,279,280,281,282,283,284,285,286,287,288,289,290,291,292,293,294,295,296,297,298,299,300,301,302,303,304,305,306,307,308,309,310,311,312,313,314,315,316,317,318,319,320,321,322,323,324,325,326,327,328,329,330,331,332,333,334,335,336,337,338,339,340,341,342,343,344,345,346,347,348,349,350,351,352,353,354,355,356,357,358,359,360,361,362,363,364,365,366,367,368,369,370,371,372,373,374,375,376,377,378,379,380,381,382,383,386,391,395,396,399,403,413,445,466,473)
ORDER BY s.assignment_id, s.code_id;

-- Aggregate inferred filename categories for the same records.
SELECT inferred_source, actor_type, COUNT(*) AS sample_count
FROM (
    SELECT s.code_id, a.actor_type,
        CASE
            WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'gpt%' THEN 'GPT_filename_prefix'
            WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'claude%' THEN 'Claude_filename_prefix'
            WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'gemini%' THEN 'Gemini_filename_prefix'
            WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'copilot%' THEN 'Copilot_filename_prefix'
            WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'ai!_%' ESCAPE '!' THEN 'AI_unspecified_filename_prefix'
            WHEN LOWER(SUBSTRING_INDEX(s.file_name, '/', -1)) LIKE 'sv!_%' ESCAPE '!' THEN 'Student_filename_prefix'
            ELSE 'Unclassified_filename'
        END AS inferred_source
    FROM code_snippets s LEFT JOIN actor a ON a.actor_id = s.actor_id
    WHERE s.code_id IN (234,235,236,237,238,239,240,241,242,243,244,245,246,247,248,249,250,251,252,253,254,255,256,257,258,259,260,261,262,263,264,265,266,267,268,269,270,271,272,273,274,275,276,277,278,279,280,281,282,283,284,285,286,287,288,289,290,291,292,293,294,295,296,297,298,299,300,301,302,303,304,305,306,307,308,309,310,311,312,313,314,315,316,317,318,319,320,321,322,323,324,325,326,327,328,329,330,331,332,333,334,335,336,337,338,339,340,341,342,343,344,345,346,347,348,349,350,351,352,353,354,355,356,357,358,359,360,361,362,363,364,365,366,367,368,369,370,371,372,373,374,375,376,377,378,379,380,381,382,383,386,391,395,396,399,403,413,445,466,473)
) q
GROUP BY inferred_source, actor_type
ORDER BY inferred_source, actor_type;
