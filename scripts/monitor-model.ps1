# Theo doi model AI-origin dang chay: bundle co bi doi khong, va chat luong
# phan loai tren cac snippet da co nhan (actor.actor_type).
#
# In 2 pham vi:
#   - toan bo DB          : giong con so trong bao cao (vd 0.77% => 0.8%)
#   - chua tung hoc       : bo cac snippet da nam trong tap train luc train, day
#                           moi la con so dung de danh gia chat luong.
# Nguong canh bao -FprThreshold ap vao pham vi "chua tung hoc".
#
# Vi du:
#   .\scripts\monitor-model.ps1
#   .\scripts\monitor-model.ps1 -Password 1234 -FprThreshold 0.10
#
# Exit code: 0 = trong nguong, 1 = co canh bao (bundle bi doi / FPR cao).

[CmdletBinding()]
param(
    [string]$ExpectedSha = "45c92093da5c798a264ffc0db0e8c6a957c92f91fde2494914cac5bc76ad7b96",
    [string]$Database = "code_plagiarism_db",
    [string]$User = "root",
    [string]$HostName = "127.0.0.1",
    [int]$Port = 3306,
    [double]$FprThreshold = 0.10,
    [double]$AiThreshold = 0.50,
    [string]$SplitFile = "",
    [string]$Mysql = "",
    [string]$Password = "",
    [string]$LogPath = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$warnings = 0

if (-not $LogPath) { $LogPath = Join-Path $root "logs/model-monitor.log" }
try {
    $logDir = Split-Path -Parent $LogPath
    if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Force -Path $logDir | Out-Null }
    Start-Transcript -Path $LogPath -Append | Out-Null
} catch {
    Write-Warning "Khong ghi duoc log ($LogPath): $($_.Exception.Message)"
}

if (-not $Mysql) {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) {
        $Mysql = $cmd.Source
    } elseif (Test-Path "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe") {
        $Mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
    } else {
        throw "Khong tim thay mysql.exe. Truyen -Mysql <duong dan>."
    }
}

if (-not $SplitFile) { $SplitFile = Join-Path $root "ml\codenet_cpp\clean\features_clean.jsonl" }

$bundle = Join-Path $root "ml/model_bundle.weka"
$sha = (Get-FileHash $bundle -Algorithm SHA256).Hash.ToLower()
Write-Output "Thoi diem : $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')"
Write-Output "Bundle    : $bundle"
Write-Output "SHA256    : $sha"
if ($sha -ne $ExpectedSha.ToLower()) {
    $short = if ($ExpectedSha.Length -ge 12) { $ExpectedSha.Substring(0,12) } else { $ExpectedSha }
    Write-Warning "Bundle KHAC ban da deploy (K3 = $short...). Co the retrain da ghi de - kiem tra lai va khoi phuc tu ml/codenet_cpp/course/model_bundle_final.weka neu can."
    $warnings++
} else {
    Write-Output "Trang thai: dung bundle K3 da deploy"
}

# Snippet da hoc luc train -> khong tinh vao FPR "chua tung hoc".
$seenIds = @{}
if (Test-Path $SplitFile) {
    foreach ($line in Get-Content $SplitFile -Encoding UTF8) {
        if (-not $line.Trim()) { continue }
        try { $o = $line | ConvertFrom-Json } catch { continue }
        if ($o.split -eq "train") { $seenIds[[int]$o.codeId] = $true }
    }
} else {
    Write-Warning "Khong thay file split ($SplitFile) - chi in duoc so cua toan bo DB."
}

$sql = @"
SELECT c.codesnippets_id, COALESCE(a.actor_type,'unknown'), c.predicted_origin,
       c.confidence_score, c.model_version
FROM code_origin_classification c
JOIN code_snippets s ON s.code_id = c.codesnippets_id
LEFT JOIN actor a ON a.actor_id = s.actor_id
ORDER BY c.codesnippets_id;
"@

$oldPwd = $env:MYSQL_PWD
if ($Password) { $env:MYSQL_PWD = $Password }
try {
    $rows = & $Mysql -h $HostName -P $Port -u $User -N -B -e $sql $Database 2>$null
} finally {
    $env:MYSQL_PWD = $oldPwd
}

if (-not $rows) {
    Write-Warning "Khong doc duoc du lieu nhan (kiem tra MYSQL_PWD / MySQL dang chay)."
    try { Stop-Transcript | Out-Null } catch { }
    exit 1
}

$scopes = @("all", "unseen")
$cells = @{}
$aiProbs = @{}
$humanProbs = @{}
foreach ($t in $scopes) {
    $cells[$t] = @{}
    $aiProbs[$t] = New-Object System.Collections.Generic.List[double]
    $humanProbs[$t] = New-Object System.Collections.Generic.List[double]
}
$versions = @{}
$ids = @{}

foreach ($line in $rows) {
    $p = $line -split "`t"
    if ($p.Count -lt 5) { continue }
    $id = [int]$p[0]
    if ($ids.ContainsKey($id)) { Write-Warning "Trung lap codesnippets_id=$id"; $warnings++ }
    $ids[$id] = $true
    $truth = $p[1]
    $prob = [double]::Parse($p[3], [Globalization.CultureInfo]::InvariantCulture)
    $versions[$p[4]] = 1

    $pred = if ($prob -ge $AiThreshold) { "ai" } elseif ($prob -ge 0.40) { "trung gian" } else { "human" }
    $targets = @("all")
    if (-not $seenIds.ContainsKey($id)) { $targets += "unseen" }

    foreach ($t in $targets) {
        $key = "$truth|$pred"
        if ($cells[$t].ContainsKey($key)) { $cells[$t][$key]++ } else { $cells[$t][$key] = 1 }
        if ($truth -eq "ai") { $aiProbs[$t].Add($prob) }
        elseif ($truth -eq "human") { $humanProbs[$t].Add($prob) }
    }
}

if ($versions.Count -gt 1) {
    Write-Warning ("DB tron nhieu model_version: " + (($versions.Keys | Sort-Object) -join ", "))
    $warnings++
}

function Get-Cell($cells, [string]$truth, [string]$pred) {
    $k = "$truth|$pred"
    if ($cells.ContainsKey($k)) { return $cells[$k] }
    return 0
}

# Bootstrap 2000 lan, seed 13 - giong FinalPick.java.
function Get-BootstrapCi($Values, [int]$N = 2000, [int]$Seed = 13) {
    if (-not $Values -or $Values.Count -eq 0) { return @([double]::NaN, [double]::NaN) }
    $rnd = New-Object System.Random($Seed)
    $boot = New-Object 'double[]' $N
    for ($b = 0; $b -lt $N; $b++) {
        $hits = 0
        for ($k = 0; $k -lt $Values.Count; $k++) {
            if ($Values[$rnd.Next($Values.Count)] -ge $AiThreshold) { $hits++ }
        }
        $boot[$b] = $hits / $Values.Count
    }
    [Array]::Sort($boot)
    return @($boot[49], $boot[1949])
}

function Format-Pct($v) {
    if ($null -eq $v -or [double]::IsNaN([double]$v)) { return "n/a" }
    return ("{0:N2}%" -f (100 * [double]$v))
}

foreach ($t in $scopes) {
    if ($t -eq "all") {
        Write-Output ""
        Write-Output "== toan bo DB =="
    } else {
        Write-Output ""
        Write-Output ("== chua tung hoc (da loai {0} mau train) ==" -f $seenIds.Count)
    }
    Write-Output "Nhan that  | AI du doan | Human | Trung gian | Tong"
    Write-Output "-----------|------------|-------|------------|-----"
    foreach ($truth in @("ai", "human", "unknown")) {
        $cAi = Get-Cell $cells[$t] $truth "ai"
        $cHuman = Get-Cell $cells[$t] $truth "human"
        $cMid = Get-Cell $cells[$t] $truth "trung gian"
        $sum = $cAi + $cHuman + $cMid
        if ($sum -eq 0) { continue }
        Write-Output ("{0,-10} | {1,10} | {2,5} | {3,10} | {4,4}" -f $truth, $cAi, $cHuman, $cMid, $sum)
    }

    $aiTotal = $aiProbs[$t].Count
    $humanTotal = $humanProbs[$t].Count
    if ($aiTotal -gt 0) {
        $tp = Get-Cell $cells[$t] "ai" "ai"
        $ci = Get-BootstrapCi $aiProbs[$t]
        Write-Output ("Recall AI  : {0} ({1}/{2})  CI95=[{3}-{4}]" -f `
            (Format-Pct ($tp / $aiTotal)), $tp, $aiTotal, (Format-Pct $ci[0]), (Format-Pct $ci[1]))
    }
    if ($humanTotal -gt 0) {
        $fp = Get-Cell $cells[$t] "human" "ai"
        $mid = Get-Cell $cells[$t] "human" "trung gian"
        $ci = Get-BootstrapCi $humanProbs[$t]
        Write-Output ("FPR human  : {0} ({1}/{2})  CI95=[{3}-{4}]  trung gian: {5}" -f `
            (Format-Pct ($fp / $humanTotal)), $fp, $humanTotal,
            (Format-Pct $ci[0]), (Format-Pct $ci[1]), (Format-Pct ($mid / $humanTotal)))
    }
}

$checkScope = if ($humanProbs["unseen"].Count -gt 0) { "unseen" } else { "all" }
$hTotal = $humanProbs[$checkScope].Count
$hFp = Get-Cell $cells[$checkScope] "human" "ai"
$fprCheck = if ($hTotal -gt 0) { $hFp / $hTotal } else { 0 }
Write-Output ""
Write-Output ("Chot: {0} FP / {1} human ({2}) = {3}" -f $hFp, $hTotal,
    $(if ($checkScope -eq "unseen") { "chua tung hoc" } else { "toan bo DB" }), (Format-Pct $fprCheck))
if ($fprCheck -gt $FprThreshold) {
    Write-Warning ("FPR {0:N2}% vuot nguong {1:N2}% -> can nhac rollback (xem course/README.md 11.1)." -f `
        (100 * $fprCheck), (100 * $FprThreshold))
    $warnings++
}

Write-Output ""
if ($warnings -eq 0) { Write-Output "Ket luan   : trong nguong" } else { Write-Output "Ket luan   : CO CANH BAO ($warnings)" }
try { Stop-Transcript | Out-Null } catch { }
exit $warnings
