param([Parameter(Mandatory)][string]$ArtifactDirectory)

$ErrorActionPreference = 'Stop'

function Assert-Rejected {
    param([scriptblock]$Action, [string]$ExpectedMessage)
    try {
        & $Action | Out-Null
    } catch {
        if ($_.Exception.Message -notlike $ExpectedMessage) { throw }
        return
    }
    throw "Expected rejection: $ExpectedMessage"
}

$resolver = Join-Path $PSScriptRoot 'resolve-release-version.ps1'
$prepare = Join-Path $PSScriptRoot 'prepare-release.ps1'
$verify = Join-Path $PSScriptRoot 'verify-release.ps1'
foreach ($tag in @('v0.0.0', 'v1.2.3', 'v1.2.3-rc.1', 'v1.2.3-0', 'v1.2.3-alpha-01')) {
    $version = & $resolver -RefType tag -RefName $tag
    if ($version -cne $tag.Substring(1)) { throw "Incorrect version for $tag" }
}
foreach ($tag in @('v1', '1.2.3', 'V1.2.3', 'v01.2.3', 'v1.02.3', 'v1.2.03',
        'v1.2.3-01', 'v1.2.3-rc..1', 'v1.2.3-', 'v1.2.3+build.1', "v1.2.3`n")) {
    Assert-Rejected { & $resolver -RefType tag -RefName $tag } 'Release tags must be*'
}
Assert-Rejected { & $prepare -Version '1.2.3-01' } 'Release tags must be*'
$revision = '0123456789abcdef0123456789abcdef01234567'
$version = & $resolver -RefType branch -RefName main -Revision $revision
if ($version -cne '0.0.0-dev.0123456789ab') { throw 'Incorrect verification version.' }
Assert-Rejected { & $resolver -RefType branch -Revision 'invalid' } 'A full Git commit SHA is required*'

$artifactRoot = (Resolve-Path -LiteralPath $ArtifactDirectory).Path
& $verify -ArtifactDirectory $artifactRoot

$tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
$fixture = [IO.Path]::GetFullPath((Join-Path $tempRoot ('dorm-jukebox-integrity-' + [guid]::NewGuid().ToString('N'))))
if ([IO.Path]::GetDirectoryName($fixture) -ne $tempRoot.TrimEnd([IO.Path]::DirectorySeparatorChar)) {
    throw 'Integrity test directory must be directly inside the system temporary directory.'
}
New-Item -ItemType Directory -Path $fixture | Out-Null
try {
    Copy-Item -Path (Join-Path $artifactRoot '*') -Destination $fixture
    $checksumPath = Join-Path $fixture 'SHA256SUMS'
    $entries = @(Get-Content -LiteralPath $checksumPath)
    $utf8 = [Text.UTF8Encoding]::new($false)
    foreach ($name in @('RUNNING.md', (Get-ChildItem -LiteralPath $fixture -Filter '*.jar').Name)) {
        $file = Join-Path $fixture $name
        $stream = [IO.File]::Open($file, [IO.FileMode]::Append, [IO.FileAccess]::Write)
        try { $stream.WriteByte(0) } finally { $stream.Dispose() }
        Assert-Rejected { & $verify -ArtifactDirectory $fixture } 'Checksum mismatch:*'
        Copy-Item -LiteralPath (Join-Path $artifactRoot $name) -Destination $file -Force
    }
    [IO.File]::WriteAllText($checksumPath, $entries[0] + "`n", $utf8)
    Assert-Rejected { & $verify -ArtifactDirectory $fixture } 'Expected checksums for*'
    [IO.File]::WriteAllText($checksumPath, ($entries[0], $entries[0] -join "`n") + "`n", $utf8)
    Assert-Rejected { & $verify -ArtifactDirectory $fixture } 'Unexpected or duplicate checksum entry.'
    [IO.File]::WriteAllText($checksumPath, ($entries -join "`n") + "`n", $utf8)
} finally {
    # The resolved target above is our unique directory directly inside temp.
    Remove-Item -LiteralPath $fixture -Recurse -Force
}
Write-Output 'Release script tests passed: version validation, standalone execution, and artifact tampering detection.'
