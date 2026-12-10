param(
    [string]$RefType = $env:GITHUB_REF_TYPE,
    [string]$RefName = $env:GITHUB_REF_NAME,
    [string]$Revision = $env:GITHUB_SHA
)

$ErrorActionPreference = 'Stop'

if ($RefType -eq 'tag') {
    $numeric = '(0|[1-9][0-9]*)'
    $preIdentifier = '(0|[1-9][0-9]*|[0-9A-Za-z-]*[A-Za-z-][0-9A-Za-z-]*)'
    $pattern = '^v' + $numeric + '\.' + $numeric + '\.' + $numeric +
        '(-' + $preIdentifier + '(\.' + $preIdentifier + ')*)?\z'
    if ($RefName -cnotmatch $pattern) {
        throw 'Release tags must be vMAJOR.MINOR.PATCH with an optional SemVer prerelease suffix.'
    }
    $RefName.Substring(1)
} else {
    if ($Revision -cnotmatch '^[0-9a-f]{40}\z') { throw 'A full Git commit SHA is required for a verification build.' }
    '0.0.0-dev.' + $Revision.Substring(0, 12)
}
