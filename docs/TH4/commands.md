# Lenh chay de chup hinh (TH4)

## Git

```powershell
git log --first-parent --oneline v1.0.0..v1.1.0
git diff --stat v1.0.0 v1.1.0
git log --first-parent --oneline course-baseline..main
git log --first-parent --no-merges --oneline course-baseline..main
```

## Build/Test

```powershell
.\gradlew.bat build
.\gradlew.bat test
```

## Tag/Release (sau khi merge PR #30)

```powershell
git switch main
git pull
git tag -a v1.1.0 -m "Release v1.1.0 - CR-01"
git push origin v1.1.0
```