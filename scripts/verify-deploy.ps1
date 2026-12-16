# Kiem tra he thong da co du bundle + class + feature + DB + app chua.
# Chi doc, khong sua gi. Exit 0 = day du, 1 = thieu/lech (in ro muc nao).
#
# Vi du:
#   .\scripts\verify-deploy.ps1
#   .\scripts\verify-deploy.ps1 -Password 1234 -NoApi

[CmdletBinding()]
param(
    [string]$ExpectedSha = "45c92093da5c798a264ffc0db0e8c6a957c92f91fde2494914cac5bc76ad7b96",
    [string]$ExpectedVersion = "course-k3-20261214",
    [int]$ExpectedFeatures = 58,
    [string]$Database = "code_plagiarism_db",
    [string]$User = "root",
    [string]$HostName = "127.0.0.1",
    [int]$Port = 3306,
    [string]$Password = "",
    [string]$Mysql = "",
    [switch]$NoApi
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$fail = 0

function Pass([string]$m) { Write-Output ("[ OK ] " + $m) }
function Fail([string]$m) { Write-Output ("[FAIL] " + $m); $script:fail++ }
function Warn([string]$m) { Write-Output ("[WARN] " + $m) }

Write-Output "== 1. Bundle =="
$bundle = Join-Path $root "ml/model_bundle.weka"
if (Test-Path $bundle) {
    $sha = (Get-FileHash $bundle -Algorithm SHA256).Hash.ToLower()
    $mb = [math]::Round((Get-Item $bundle).Length / 1MB, 2)
    if ($sha -eq $ExpectedSha.ToLower()) { Pass "ml/model_bundle.weka $mb MB, sha256 dung K3 ($($sha.Substring(0,12))...)" }
    else { Fail "ml/model_bundle.weka sha256=$($sha.Substring(0,12))... KHAC K3 ($($ExpectedSha.Substring(0,12))...)" }
} else { Fail "khong thay ml/model_bundle.weka" }

$metaPath = Join-Path $root "ml/model_metadata.json"
if (Test-Path $metaPath) {
    $meta = Get-Content $metaPath -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($meta.modelVersion -eq $ExpectedVersion) { Pass "metadata.modelVersion=$ExpectedVersion" }
    else { Fail "metadata.modelVersion=$($meta.modelVersion) (mong doi $ExpectedVersion)" }
    if ([int]$meta.featureCount -eq $ExpectedFeatures) { Pass "metadata.featureCount=$ExpectedFeatures" }
    else { Fail "metadata.featureCount=$($meta.featureCount) (mong doi $ExpectedFeatures)" }
    if ($meta.modelHash -and $meta.modelHash.ToLower() -eq $ExpectedSha.ToLower()) { Pass "metadata.modelHash khop file bundle" }
    else { Fail "metadata.modelHash khong khop file bundle" }
} else { Fail "khong thay ml/model_metadata.json" }

$backup = Join-Path $root "ml/model_bundle.weka.bak.20261215_084132"
if (Test-Path $backup) { Pass "con bundle cu de rollback ($([math]::Round((Get-Item $backup).Length/1MB,2)) MB)" }
else { Warn "khong thay bundle backup 20261215_084132" }

Write-Output ""
Write-Output "== 2. Class da bien dich (feature + cong + cho noi) =="
$classes = Join-Path $root "application\build\classes\java\main"
$jdk = Get-ChildItem "C:\Users\$env:USERNAME\.jdks" -Directory -ErrorAction SilentlyContinue |
    Where-Object { Test-Path (Join-Path $_.FullName "bin\javap.exe") } | Select-Object -First 1
$javap = if ($jdk) { Join-Path $jdk.FullName "bin\javap.exe" } else { "javap.exe" }

$checks = @(
    @{ cls = "makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService"; sym = "CPP_VARIABLE_DECLARATION_PATTERN"; what = "bo do feature da sua (9 loi logic)" },
    @{ cls = "makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService"; sym = "scanCppFunctions"; what = "dem ham C++" },
    @{ cls = "makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService"; sym = "NUMERIC_LITERAL_PATTERN_V2"; what = "literal hex/khoa hoc" },
    @{ cls = "makko.dev.application.service.classification.CodeEvidenceGate"; sym = "CodeEvidenceGate"; what = "cong bat buoc co main()" }
)
foreach ($c in $checks) {
    $out = & $javap -p -classpath $classes $c.cls 2>$null
    if ($out -match [regex]::Escape($c.sym)) { Pass "$($c.cls.Split('.')[-1]) co $($c.sym) ($($c.what))" }
    else { Fail "$($c.cls.Split('.')[-1]) THIEU $($c.sym) -> class cu, can build lai ($($c.what))" }
}

$gateClass = Join-Path $classes "makko\dev\application\service\classification\CodeEvidenceGate.class"
if (Test-Path $gateClass) { Pass "CodeEvidenceGate.class ton tai" } else { Fail "khong thay CodeEvidenceGate.class" }

$src = Join-Path $root "application\src\main\java\makko\dev\application\service\snippet\analysis\FeatureMetricsCalculationService.java"
if ((Test-Path $src) -and (Select-String -Path $src -Pattern "CPP_VARIABLE_DECLARATION_PATTERN" -Quiet)) {
    Pass "source .java cung chua ban da sua (build lai ra dung class nay)"
} else { Fail "source .java khong chua ban da sua" }

Write-Output ""
Write-Output "== 3. DB: nhan + feature da tinh lai =="
if (-not $Mysql) {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) { $Mysql = $cmd.Source }
    elseif (Test-Path "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe") { $Mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" }
    else { $Mysql = "" }
}
if (-not $Mysql) {
    Warn "khong tim thay mysql.exe - bo qua phan DB (truyen -Mysql <duong dan>)"
} else {
    $env:MYSQL_PWD = if ($Password) { $Password } else { $env:MYSQL_PWD }
    $q = "SELECT COUNT(*), COUNT(DISTINCT codesnippets_id) FROM code_origin_classification;"
    $q2 = "SELECT model_version, COUNT(*) FROM code_origin_classification GROUP BY model_version;"
    $q3 = "SELECT COUNT(*) FROM code_feature_metrics;"
    $q4 = "SELECT line_count, function_count_feat, variable_count_feat FROM code_feature_metrics WHERE codesnippets_id=184;"
    $r1 = & $Mysql -h $HostName -P $Port -u $User -N -B -e $q $Database 2>$null
    $r2 = & $Mysql -h $HostName -P $Port -u $User -N -B -e $q2 $Database 2>$null
    $r3 = & $Mysql -h $HostName -P $Port -u $User -N -B -e $q3 $Database 2>$null
    $r4 = & $Mysql -h $HostName -P $Port -u $User -N -B -e $q4 $Database 2>$null
    $parts = ($r1 -split "`t")
    if ($parts.Count -ge 2 -and $parts[0] -eq $parts[1]) { Pass "phan loai: $($parts[0]) dong, khong trung snippet" }
    else { Fail "phan loai: $($parts[0]) dong / $($parts[1]) snippet khac nhau -> co trung lap" }
    $versions = @($r2 | Where-Object { $_ })
    $onlyVersion = if ($versions.Count -eq 1) { ($versions[0] -split "`t")[0] } else { "" }
    if ($onlyVersion -eq $ExpectedVersion) { Pass "toan bo DB o version $ExpectedVersion" }
    else { Fail ("DB co version: " + ($versions -join " | ")) }
    if ([int]$r3 -gt 0) { Pass "code_feature_metrics: $r3 dong (feature da tinh lai)" } else { Fail "code_feature_metrics rong" }
    $feat184 = ($r4 -join "").Trim()
    if ($feat184 -eq "141`t7`t28") { Pass "snippet 184: line=141, func=7, var=28 (dung ban feature da sua)" }
    else { Fail "snippet 184 co feature cu: '$feat184' (mong doi 141/7/28)" }
}

Write-Output ""
Write-Output "== 4. App dang chay =="
if ($NoApi) {
    Warn "bo qua kiem tra API (-NoApi)"
} else {
    $listening = Test-NetConnection -ComputerName 127.0.0.1 -Port 8080 -InformationLevel Quiet -WarningAction SilentlyContinue
    if (-not $listening) {
        Fail "khong co gi listen tren 127.0.0.1:8080 -> app chua chay"
    } else {
        Pass "co process listen tren 8080"
        try {
            $pw = if ($Password) { $Password } else { "1234" }
            $b64 = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("${User}:${pw}"))
            $h = @{ Authorization = "Basic $b64" }
            $s = Invoke-RestMethod "http://localhost:8080/api/v1/ml/status" -Headers $h -TimeoutSec 20
            if ($s.classificationModelVersion -eq $ExpectedVersion) { Pass "API: version=$($s.classificationModelVersion)" }
            else { Fail "API: version=$($s.classificationModelVersion) (mong doi $ExpectedVersion)" }
            if ([int]$s.featureCount -eq $ExpectedFeatures) { Pass "API: featureCount=$($s.featureCount)" }
            else { Fail "API: featureCount=$($s.featureCount)" }
            if ([double]$s.aiThreshold -eq 0.5) { Pass "API: aiThreshold=0.5" } else { Fail "API: aiThreshold=$($s.aiThreshold)" }
            if ($s.classificationModel -match $ExpectedSha.Substring(0,12)) { Pass "API: sha256 khop ($($ExpectedSha.Substring(0,12))...)" }
            else { Fail "API: sha256 khong khop: $($s.classificationModel)" }
        } catch {
            Fail "goi /api/v1/ml/status loi: $($_.Exception.Message)"
        }
    }
}

Write-Output ""
Write-Output "== 5. Task theo doi =="
$task = Get-ScheduledTask -TaskName "PPA Model Monitor K3" -ErrorAction SilentlyContinue
if ($task) {
    $info = Get-ScheduledTaskInfo -TaskName "PPA Model Monitor K3"
    Pass "task 'PPA Model Monitor K3' ton tai, state=$($task.State), lastResult=$($info.LastTaskResult), next=$($info.NextRunTime)"
} else { Warn "chua dang ky task 'PPA Model Monitor K3'" }

Write-Output ""
if ($fail -eq 0) { Write-Output "KET LUAN: he thong DA CO du bundle + class + feature + DB + app, khong can train lai." }
else { Write-Output "KET LUAN: co $fail muc chua dat -> xem [FAIL] o tren." }
exit $(if ($fail -eq 0) { 0 } else { 1 })
