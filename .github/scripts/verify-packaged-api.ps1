param(
    [Parameter(Mandatory)][string]$Jar,
    [Parameter(Mandatory)][string]$WorkingDirectory
)

$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $Jar).Path
$directory = (Resolve-Path -LiteralPath $WorkingDirectory).Path
$database = Join-Path $directory 'api-smoke.db'
if (Test-Path -LiteralPath $database) { throw 'API verification requires a fresh database path.' }
$javaCommand = (Get-Command java -ErrorAction Stop).Source
$listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
try {
    $listener.Start()
    $port = $listener.LocalEndpoint.Port
} finally {
    $listener.Stop()
}
$origin = "http://127.0.0.1:$port"
$handler = [Net.Http.HttpClientHandler]::new()
$handler.UseProxy = $false
$handler.AllowAutoRedirect = $false
$httpClient = [Net.Http.HttpClient]::new($handler)
$httpClient.Timeout = [TimeSpan]::FromSeconds(5)

function Start-PackagedServer {
    $info = [Diagnostics.ProcessStartInfo]::new()
    $info.FileName = $javaCommand
    $info.WorkingDirectory = $directory
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.Environment['PORT'] = "$port"
    $info.Environment['JUKEBOX_DB'] = $database
    foreach ($argument in @('-cp', $jarPath, 'jukebox.http.SongRequestApiKt')) {
        $info.ArgumentList.Add($argument)
    }
    $process = [Diagnostics.Process]::Start($info)
    [PSCustomObject]@{
        Process = $process
        Stdout = $process.StandardOutput.ReadToEndAsync()
        Stderr = $process.StandardError.ReadToEndAsync()
    }
}

function Wait-PackagedServer {
    param($Server)
    $deadline = [Diagnostics.Stopwatch]::StartNew()
    while ($deadline.Elapsed.TotalSeconds -lt 20) {
        if ($Server.Process.HasExited) {
            throw ('Packaged API exited before startup: ' + $Server.Stderr.GetAwaiter().GetResult())
        }
        $connection = [Net.Sockets.TcpClient]::new()
        try {
            $connection.Connect('127.0.0.1', $port)
            return
        } catch [Net.Sockets.SocketException] {
            Start-Sleep -Milliseconds 100
        } finally {
            $connection.Dispose()
        }
    }
    throw 'Packaged API did not start within 20 seconds.'
}

function Stop-PackagedServer {
    param($Server)
    try {
        if (-not $Server.Process.HasExited) {
            $Server.Process.Kill($true)
            if (-not $Server.Process.WaitForExit(5000)) { throw 'Packaged API did not stop within 5 seconds.' }
        }
        # Drain both redirected streams before disposing the process.
        $null = $Server.Stdout.GetAwaiter().GetResult()
        $null = $Server.Stderr.GetAwaiter().GetResult()
    } finally {
        $Server.Process.Dispose()
    }
}

function Invoke-PackagedApi {
    param([string]$Method, [string]$Path, [int]$ExpectedStatus, [string]$Body)
    $request = [Net.Http.HttpRequestMessage]::new(
        [Net.Http.HttpMethod]::new($Method.ToUpperInvariant()), [Uri]($origin + $Path)
    )
    $response = $null
    try {
        if ($PSBoundParameters.ContainsKey('Body')) {
            $request.Content = [Net.Http.StringContent]::new($Body, [Text.Encoding]::UTF8, 'application/json')
        }
        # Default completion buffers the full response body within HttpClient.Timeout.
        $response = $httpClient.SendAsync($request).GetAwaiter().GetResult()
        if ([int]$response.StatusCode -ne $ExpectedStatus) {
            throw "$Method $Path returned HTTP $([int]$response.StatusCode), expected $ExpectedStatus."
        }
        [PSCustomObject]@{
            StatusCode = [int]$response.StatusCode
            Content = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        }
    } finally {
        if ($null -ne $response) { $response.Dispose() }
        $request.Dispose()
    }
}

function Assert-ApiError {
    param($Response, [string]$ExpectedCode)
    if (($Response.Content | ConvertFrom-Json).code -cne $ExpectedCode) {
        throw "Expected API error $ExpectedCode."
    }
}

$server = $null
try {
    $server = Start-PackagedServer
    Wait-PackagedServer $server
    $nickname = '小林'
    $title = '晴天 "Live" \ acoustic'
    $body = @{ nickname = $nickname; songTitle = $title } | ConvertTo-Json
    $response = Invoke-PackagedApi -Method Post -Path '/api/requests' -ExpectedStatus 201 -Body $body
    $created = $response.Content | ConvertFrom-Json
    if ([string]::IsNullOrWhiteSpace($created.id) -or $created.status -cne 'PENDING' -or
        $created.nickname -cne $nickname -or $created.songTitle -cne $title -or $created.requestOrder -ne 1) {
        throw 'Packaged API did not preserve the created request.'
    }
    $requestPath = '/api/requests/' + [Uri]::EscapeDataString($created.id)
    $null = Invoke-PackagedApi -Method Delete -Path $requestPath -ExpectedStatus 204
    $repeated = Invoke-PackagedApi -Method Delete -Path $requestPath -ExpectedStatus 409
    Assert-ApiError $repeated 'INVALID_STATE_TRANSITION'
    $missing = Invoke-PackagedApi -Method Delete -Path '/api/requests/missing-request' -ExpectedStatus 404
    Assert-ApiError $missing 'REQUEST_NOT_FOUND'
    $invalid = Invoke-PackagedApi -Method Post -Path '/api/requests' -ExpectedStatus 400 -Body '{"nickname":" ","songTitle":"Song"}'
    Assert-ApiError $invalid 'VALIDATION_ERROR'

    $body = @{ nickname = 'Zhou'; songTitle = 'Restart Song' } | ConvertTo-Json
    $response = Invoke-PackagedApi -Method Post -Path '/api/requests' -ExpectedStatus 201 -Body $body
    $pending = $response.Content | ConvertFrom-Json
    if ([string]::IsNullOrWhiteSpace($pending.id) -or $pending.status -cne 'PENDING' -or $pending.requestOrder -ne 2) {
        throw 'Packaged API did not create the pending restart request.'
    }
    $previousServer = $server
    $server = $null
    Stop-PackagedServer $previousServer
    $server = Start-PackagedServer
    Wait-PackagedServer $server
    $requestPath = '/api/requests/' + [Uri]::EscapeDataString($pending.id)
    $null = Invoke-PackagedApi -Method Delete -Path $requestPath -ExpectedStatus 204
    $response = Invoke-PackagedApi -Method Post -Path '/api/requests' -ExpectedStatus 201 -Body $body
    if (($response.Content | ConvertFrom-Json).requestOrder -ne 3) {
        throw 'Request order did not survive the packaged service restart.'
    }
    Write-Output 'Packaged API passed create/cancel, Unicode, error-code, and process-restart persistence checks.'
} finally {
    try {
        if ($null -ne $server) { Stop-PackagedServer $server }
    } finally {
        $httpClient.Dispose()
    }
}
