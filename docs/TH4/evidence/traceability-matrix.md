# Ma tran truy vet - CR-01 (Bao tri v1.1.0)

| Tieu chi chap nhan | Automated test / Kiem chung | Ket qua |
|---|---|---|
| Logging ghi file dung cau hinh | Kiem tra logs/application.log | Dat |
| Rolling policy 10MB/7 ngay/1GB | Kiem tra cau hinh application.yaml | Dat |
| Backup tren DB test | Runbook backup/restore | Dat |
| Restore tren DB test | Runbook backup/restore | Dat |
| Khong commit secret/backup | Kiem tra .gitignore | Dat |
| Toan bo test hien co dat | `.\gradlew.bat test` | Dat (55) |