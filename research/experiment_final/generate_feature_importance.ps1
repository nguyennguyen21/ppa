$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$cacheRoot = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'

# Find a local JDK. Prefer JAVA_HOME, then the IntelliJ bundled runtime/JDK.
$jdkCandidates = @()
if ($env:JAVA_HOME) { $jdkCandidates += $env:JAVA_HOME }
$jetBrainsRoot = Join-Path $env:ProgramFiles 'JetBrains'
if (Test-Path $jetBrainsRoot) {
    $jdkCandidates += Get-ChildItem $jetBrainsRoot -Directory | ForEach-Object { Join-Path $_.FullName 'jbr' }
}
$jdkHome = $jdkCandidates | Where-Object { Test-Path (Join-Path $_ 'bin\javac.exe') } | Select-Object -First 1
if (-not $jdkHome) { throw 'JDK with javac.exe was not found. Install a JDK or set JAVA_HOME.' }

$patterns = @(
    'weka-stable\\3\.8\.6\\.*\\weka-stable-3\.8\.6\.jar$',
    'bounce\\0\.18\\.*\\bounce-0\.18\.jar$',
    'java-cup-runtime\\11b-20160615\\.*\\java-cup-runtime-11b-20160615\.jar$',
    'jackson-annotations\\2\.21\\.*\\jackson-annotations-2\.21\.jar$',
    'jackson-core\\2\.21\.5\\.*\\jackson-core-2\.21\.5\.jar$',
    'jackson-databind\\2\.21\.5\\.*\\jackson-databind-2\.21\.5\.jar$'
)
$jars = Get-ChildItem $cacheRoot -Recurse -Filter *.jar | Where-Object {
    $candidate = $_.FullName
    foreach ($pattern in $patterns) { if ($candidate -match $pattern) { return $true } }
    return $false
} | Select-Object -ExpandProperty FullName
if ($jars.Count -ne 6) { throw "Missing required Gradle libraries: found $($jars.Count)/6 JAR files." }

$source = Join-Path $PSScriptRoot 'compute_feature_importance.java'
$tempClasses = Join-Path $env:TEMP 'ppa-feature-importance-classes'
if (Test-Path $tempClasses) { Remove-Item -LiteralPath $tempClasses -Recurse -Force }
New-Item -ItemType Directory -Path $tempClasses | Out-Null
$classpath = $jars -join ';'

Push-Location $projectRoot
try {
    & (Join-Path $jdkHome 'bin\javac.exe') -encoding UTF-8 -cp $classpath -d $tempClasses $source
    if ($LASTEXITCODE -ne 0) { throw 'Could not compile the permutation-importance utility.' }
    & (Join-Path $jdkHome 'bin\java.exe') -cp "$classpath;$tempClasses" compute_feature_importance
    if ($LASTEXITCODE -ne 0) { throw 'Permutation-importance computation failed.' }
}
finally {
    Pop-Location
    if (Test-Path $tempClasses) { Remove-Item -LiteralPath $tempClasses -Recurse -Force }
}
