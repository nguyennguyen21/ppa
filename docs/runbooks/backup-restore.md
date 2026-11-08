# Database Backup and Restore Runbook

## 1. Purpose

This document describes the procedures for backing up and restoring the MySQL database used by the application.

The purpose is to protect database information and provide a recovery procedure when data is accidentally modified, deleted, or lost.

## 2. Scope

- Database management system: MySQL 8.0.
- Main database: `code_plagiarism_db`.
- Test database: `code_plagiarism_db_test`.
- Backup format: SQL dump (`.sql`).
- Backup directory: `backups/`.

All destructive backup and restore tests must use the test database. Never perform destructive tests on the main database.

## 3. Recovery Objectives

| Metric | Target |
|---|---|
| RPO | 24 hours |
| RTO | 30 minutes |

These values are proposed recovery objectives and must be validated through actual testing.

## 4. Prerequisites

- MySQL Server is running.
- MySQL client and `mysqldump` are installed.
- Valid database credentials are available.
- The backup directory exists.
- The target database is verified before restoration.

## 5. Backup Procedure

Create a backup using:

```powershell
mysqldump -u root -p code_plagiarism_db_test --result-file="backups/backup.sql"
```

Verify that the backup file exists and has a non-zero size.

## 6. Restore Procedure

Connect to MySQL:

```powershell
mysql -u root -p
```

Select the test database:

```sql
USE code_plagiarism_db_test;
```

Restore the SQL backup:

```sql
SOURCE C:/path/to/backup.sql;
```

## 7. Verification

After restoration, verify the tables and records:

```sql
SHOW TABLES;
SELECT * FROM backup_test ORDER BY id;
```

Compare the restored records with the original data captured before backup.

## 8. Security

- Database passwords must not be committed to Git.
- Backup files must not be committed to Git.
- The `/backups/` directory is excluded through `.gitignore`.
- Restore operations must target the verified database.

## 9. Test Results

| Test | Expected result | Actual result |
|---|---|---|
| Backup creation | SQL file created successfully | Pending verification |
| Data modification | Test records are modified | Pending verification |
| Data deletion | Selected test record is deleted | Pending verification |
| Restore | Original records are recovered | Pending verification |
| Data verification | Restored data matches original data | Pending verification |

Update the actual results and measured backup/restore times after completing the test.