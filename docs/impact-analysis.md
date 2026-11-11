# Impact Analysis - CR-01 (Bảo trì v1.1.0)

## 1. Thong tin chung

- Change Request: CR-01 - Bo sung logging va backup/restore cho he thong PPA
- Branch: `cr/CR-01-<TenCR>`
- Pull Request: #30 (Closes #19)
- Pham vi: Logging rolling file, runbook backup/restore, kiem thu va CI.

## 2. Chuc nang bi tac dong

| Chuc nang | Tac dong | Bo test hoi quy |
|---|---|---|
| Van hanh / Logging | Truc tiep | Kiem tra log file, rolling policy |
| Backup/Restore CSDL | Truc tiep | Kiem tra backup.sql, restore tren DB test |
| Phat hien dao van | Gia tiep | Test hien co cua application module |
| CI/Build | Gia tiep | `.\gradlew.bat build`, `.\gradlew.bat test` |

## 3. Tieu chi chap nhan

1. Ung dung ghi log ra file theo cau hinh trong `presentation/src/main/resources/application.yaml`.
2. Rolling policy: 10MB/file, 7 ngay, tong 1GB.
3. Runbook backup/restore su dung DB test `code_plagiarism_db_test`.
4. Khong commit secret va backup file (`.gitignore`).
5. Toan bo test hien co van dat.

## 4. Bo test hoi quy

- Toan bo automated test chay tren CI (55 test).
- Test case thu cong tu TH2.
- Checklist smoke test `docs/testing/smoke-test.md`.

## 5. Phat hien khi hien thuc

- (Cap nhat trong PR #30 neu phat hien them tac dong.)