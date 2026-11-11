# Smoke Test Checklist (PPA)

## 1. Build & Run

- `.\gradlew.bat build` thanh cong.
- Ung dung khoi dong khong loi.

## 2. Chuc nang co ban

- Upload / xu ly code snippet.
- Phat hien dao van (token clone, AST).
- Tinh toan do tuong dong.

## 3. Logging

- File log duoc tao tai `logs/application.log`.
- Rolling file hoat dong theo cau hinh.

## 4. Backup/Restore

- Tao backup `backups/backup.sql` tren DB test.
- Restore thanh cong tren `code_plagiarism_db_test`.
- Du lieu sau restore khop ban goc.

## 5. Bao mat

- Khong co secret trong code.
- Backup file khong duoc commit.

## 6. Ket qua

| STT | Kiem tra | Ket qua | Ghi chu |
|---|---|---|---|
| 1 | Build |  |  |
| 2 | Khoi dong |  |  |
| 3 | Logging |  |  |
| 4 | Backup/Restore |  |  |
| 5 | Phat hien dao van |  |  |