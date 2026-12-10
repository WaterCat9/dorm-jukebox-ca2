param([Parameter(Mandatory)][string]$ArtifactDirectory)

$ErrorActionPreference = 'Stop'

function Invoke-ReleaseJar {
    param([string]$Jar, [string]$Directory, [string[]]$JarArguments)
    $javaCommand = (Get-Command java -ErrorAction Stop).Source
    $startInfo = [System.Diagnostics.ProcessStartInfo]::new()
    $startInfo.FileName = $javaCommand
    $startInfo.WorkingDirectory = $Directory
    $startInfo.UseShellExecute = $false
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    foreach ($argument in (@('-jar', $Jar) + $JarArguments)) { $startInfo.ArgumentList.Add($argument) }
    $jarProcess = [System.Diagnostics.Process]::Start($startInfo)
    try {
        $stdoutTask = $jarProcess.StandardOutput.ReadToEndAsync()
        $stderrTask = $jarProcess.StandardError.ReadToEndAsync()
        if (-not $jarProcess.WaitForExit(15000)) {
            $jarProcess.Kill($true)
            $jarProcess.WaitForExit()
            throw 'Release JAR exceeded the 15-second smoke-test limit.'
        }
        [PSCustomObject]@{
            ExitCode = $jarProcess.ExitCode
            Output = $stdoutTask.GetAwaiter().GetResult()
            ErrorOutput = $stderrTask.GetAwaiter().GetResult()
        }
    } finally {
        $jarProcess.Dispose()
    }
}

$artifactRoot = (Resolve-Path -LiteralPath $ArtifactDirectory).Path
$jarFiles = @(Get-ChildItem -LiteralPath $artifactRoot -Filter 'dorm-jukebox-*.jar' -File)
if ($jarFiles.Count -ne 1) { throw 'Expected exactly one executable JAR.' }
$expectedNames = @($jarFiles[0].Name, 'RUNNING.md')
$entries = @(Get-Content -LiteralPath (Join-Path $artifactRoot 'SHA256SUMS'))
if ($entries.Count -ne 2) { throw 'Expected checksums for the JAR and RUNNING.md.' }
$checksums = @{}
foreach ($entry in $entries) {
    if ($entry -cnotmatch '^([a-f0-9]{64})  ([A-Za-z0-9.-]+)$') { throw 'Invalid checksum entry.' }
    $hash = $Matches[1]
    $name = $Matches[2]
    if ($name -cnotin $expectedNames -or $checksums.ContainsKey($name)) { throw 'Unexpected or duplicate checksum entry.' }
    $checksums[$name] = $hash
}

$tempRoot = [System.IO.Path]::GetFullPath([System.IO.Path]::GetTempPath())
$testDirectory = Join-Path $tempRoot ('dorm-jukebox-release-' + [guid]::NewGuid().ToString('N'))
$resolvedTestDirectory = [System.IO.Path]::GetFullPath($testDirectory)
if ([System.IO.Path]::GetDirectoryName($resolvedTestDirectory) -ne $tempRoot.TrimEnd([System.IO.Path]::DirectorySeparatorChar)) {
    throw 'Release test directory must be directly inside the system temporary directory.'
}
New-Item -ItemType Directory -Path $resolvedTestDirectory | Out-Null
try {
    foreach ($name in ($expectedNames + 'SHA256SUMS')) {
        Copy-Item -LiteralPath (Join-Path $artifactRoot $name) -Destination (Join-Path $resolvedTestDirectory $name)
    }
    foreach ($name in $expectedNames) {
        $actualHash = (Get-FileHash -LiteralPath (Join-Path $resolvedTestDirectory $name) -Algorithm SHA256).Hash
        if ($actualHash -ine $checksums[$name]) { throw "Checksum mismatch: $name" }
    }
    $jarPath = Join-Path $resolvedTestDirectory $jarFiles[0].Name
    $archive = [System.IO.Compression.ZipFile]::OpenRead($jarPath)
    try {
        foreach ($requiredClass in @('jukebox/cli/MainKt.class', 'kotlin/Unit.class', 'org/sqlite/JDBC.class')) {
            if ($null -eq $archive.GetEntry($requiredClass)) { throw "Release JAR is missing $requiredClass" }
        }
    } finally {
        $archive.Dispose()
    }
    $help = Invoke-ReleaseJar -Jar $jarPath -Directory $resolvedTestDirectory -JarArguments @('--help')
    if ($help.ExitCode -ne 0 -or $help.Output -notmatch '^Usage: dorm-jukebox' -or $help.ErrorOutput.Length -ne 0) {
        throw 'Release JAR failed its standalone help check.'
    }
    $invalid = Invoke-ReleaseJar -Jar $jarPath -Directory $resolvedTestDirectory -JarArguments @('unknown')
    if ($invalid.ExitCode -ne 2 -or $invalid.Output.Length -ne 0 -or $invalid.ErrorOutput -notmatch 'Usage:') {
        throw 'Release JAR failed its standalone invalid-argument check.'
    }
    & (Join-Path $PSScriptRoot 'verify-packaged-api.ps1') -Jar $jarPath -WorkingDirectory $resolvedTestDirectory
    Write-Output 'Release JAR passed checksum, CLI, and real API checks outside the checkout.'
} finally {
    # The resolved target was verified above as our unique directory directly inside temp.
    Remove-Item -LiteralPath $resolvedTestDirectory -Recurse -Force
}
