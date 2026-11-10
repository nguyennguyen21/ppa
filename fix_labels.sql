-- Fix actor_type for the 25 AI-generated snippets (uploaded as human by mistake)
-- file_name includes folder path "code C++/...", so match on basename only.

UPDATE actor a
JOIN code_snippets cs ON cs.code_id = a.code_id
SET a.actor_type = 'ai'
WHERE SUBSTRING_INDEX(cs.file_name, '/', -1) IN (
'NguyễnVănAn.cpp','TrầnThịBình.cpp','LêHoàngCường.cpp','PhạmMinhĐức.cpp','HoàngThịEm.cpp',
'VũQuangPhúc.cpp','ĐặngThuHà.cpp','BùiTấnKhoa.cpp','NgôThịLan.cpp','ĐỗVănMinh.cpp',
'PhanThịNgọc.cpp','LýVănPhong.cpp','TrươngThịQuỳnh.cpp','ĐinhVănRạng.cpp','MaiThịSương.cpp',
'CaoVănTài.cpp','LươngThịUyên.cpp','TạVănViệt.cpp','ChuThịXuân.cpp','PhùngVănYên.cpp',
'HồThịZến.cpp','LâmVănBảo.cpp','TôThịChâu.cpp','DươngVănĐại.cpp','KhổngThịDiệp.cpp'
);

-- Verify
SELECT actor_type, COUNT(*) FROM actor GROUP BY actor_type;