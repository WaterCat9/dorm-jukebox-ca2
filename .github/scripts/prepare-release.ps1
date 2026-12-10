param([Parameter(Mandatory)][string]$Version)

$ErrorActionPreference = 'Stop'
$null = & (Join-Path $PSScriptRoot 'resolve-release-version.ps1') -RefType tag -RefName ("v" + $Version)
$root = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$jarName = "dorm-jukebox-$Version.jar"
$sourceJar = Join-Path $root "build/libs/$jarName"
if (-not (Test-Path -LiteralPath $sourceJar -PathType Leaf)) { throw "Missing executable JAR: $sourceJar" }
$destination = Join-Path $root 'build/release'
New-Item -ItemType Directory -Path $destination -Force | Out-Null
Copy-Item -LiteralPath $sourceJar -Destination (Join-Path $destination $jarName)
$instructions = [System.IO.File]::ReadAllText((Join-Path $root 'docs/release-running.md'))
$instructions = $instructions.Replace('@VERSION@', $Version)
$utf8 = [System.Text.UTF8Encoding]::new($false)
[System.IO.File]::WriteAllText((Join-Path $destination 'RUNNING.md'), $instructions, $utf8)
$checksums = foreach ($name in @($jarName, 'RUNNING.md')) {
    $hash = (Get-FileHash -LiteralPath (Join-Path $destination $name) -Algorithm SHA256).Hash.ToLowerInvariant()
    "$hash  $name"
}
[System.IO.File]::WriteAllText((Join-Path $destination 'SHA256SUMS'), ($checksums -join "`n") + "`n", $utf8)
Write-Output "Prepared release files in $destination"
