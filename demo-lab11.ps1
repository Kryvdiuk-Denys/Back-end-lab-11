$ErrorActionPreference = 'Stop'

function Send-CsvImport {
    param([string]$Uri, [string]$Token, [string]$Path)

    $client = [System.Net.Http.HttpClient]::new()
    $multipart = [System.Net.Http.MultipartFormDataContent]::new()
    $stream = [System.IO.File]::OpenRead($Path)
    try {
        $client.DefaultRequestHeaders.Authorization = [System.Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token)
        $fileContent = [System.Net.Http.StreamContent]::new($stream)
        $fileContent.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse('text/csv')
        $multipart.Add($fileContent, 'file', [System.IO.Path]::GetFileName($Path))
        $response = $client.PostAsync($Uri, $multipart).GetAwaiter().GetResult()
        $body = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        return [pscustomobject]@{ StatusCode = [int]$response.StatusCode; Body = $body }
    }
    finally {
        $multipart.Dispose()
        $client.Dispose()
    }
}

Push-Location $PSScriptRoot
$csvPath = $null
try {
    $token = $null
    for ($attempt = 1; $attempt -le 36; $attempt++) {
        try {
            $token = Invoke-RestMethod `
                -Uri 'http://localhost:8081/realms/coworking/protocol/openid-connect/token' `
                -Method Post `
                -ContentType 'application/x-www-form-urlencoded' `
                -Body @{ grant_type = 'password'; client_id = 'coworking-api'; client_secret = 'api-secret'; username = 'admin'; password = 'admin' } `
                -TimeoutSec 10
            break
        }
        catch { Start-Sleep -Seconds 2 }
    }
    if (-not $token.access_token) { throw 'Keycloak did not issue an ADMIN token; check docker compose logs keycloak.' }
    $headers = @{ Authorization = "Bearer $($token.access_token)" }
    $apiReady = $false
    for ($attempt = 1; $attempt -le 30; $attempt++) {
        try {
            Invoke-RestMethod -Uri 'http://localhost:8082/api/workspaces' -Headers $headers -TimeoutSec 5 | Out-Null
            $apiReady = $true
            break
        }
        catch { Start-Sleep -Seconds 2 }
    }
    if (-not $apiReady) { throw 'workspace-service did not become ready; check docker compose logs workspace-service.' }
    $runId = Get-Date -Format 'yyyyMMddHHmmss'
    $code = "WS-$runId"
    $csvPath = Join-Path $env:TEMP "lab11-$runId.csv"
    @(
        'code,name,type,capacity,hourlyRate,active'
        "$code,Lab 11 Desk $runId,DESK,1,95.00,true"
        "WS-${runId}2,Lab 11 Room $runId,ROOM,6,280.00,true"
    ) | Set-Content -Path $csvPath -Encoding UTF8

    $accepted = Send-CsvImport `
        -Uri 'http://localhost:8082/api/admin/workspaces/import' `
        -Token $token.access_token `
        -Path $csvPath
    if ($accepted.StatusCode -ne 202) { throw "Expected HTTP 202; got $($accepted.StatusCode): $($accepted.Body)" }
    $executionId = ($accepted.Body | ConvertFrom-Json).executionId

    $status = $null
    for ($attempt = 1; $attempt -le 30; $attempt++) {
        $status = Invoke-RestMethod -Uri "http://localhost:8082/api/admin/workspaces/import/$executionId" -Headers $headers -TimeoutSec 10
        if ($status.status -in @('COMPLETED', 'FAILED', 'STOPPED')) { break }
        Start-Sleep -Seconds 1
    }
    if ($status.status -ne 'COMPLETED') { throw "Import ended with $($status.status): $($status.error)" }

    $duplicate = Send-CsvImport `
        -Uri 'http://localhost:8082/api/admin/workspaces/import' `
        -Token $token.access_token `
        -Path $csvPath
    if ($duplicate.StatusCode -ne 409) { throw "Expected duplicate upload HTTP 409; got $($duplicate.StatusCode)" }

    $workspaces = Invoke-RestMethod -Uri 'http://localhost:8082/api/workspaces' -Headers $headers -TimeoutSec 10
    $workspace = $workspaces | Where-Object { $_.code -eq $code } | Select-Object -First 1
    $history = Invoke-RestMethod -Uri "http://localhost:8082/api/admin/audit/workspace/$($workspace.id)" -Headers $headers -TimeoutSec 10
    $importRevision = $history | Where-Object { $_.changedBy -eq 'csv-import' } | Select-Object -First 1
    if (-not $workspace -or -not $importRevision) { throw 'Workspace or csv-import audit revision was not found.' }

    Write-Host ''
    Write-Host 'LAB 11 - AUDITING AND CSV IMPORT'
    [pscustomobject]@{
        AcceptedHTTP = $accepted.StatusCode
        ExecutionId = $executionId
        Status = $status.status
        Read = $status.readCount
        Written = $status.writeCount
        Filtered = $status.filterCount
        Skipped = $status.skipCount
        DuplicateHTTP = $duplicate.StatusCode
        AuditBy = $importRevision.changedBy
        Revision = $importRevision.revision
        RevisionAt = $importRevision.changedAt
    } | Format-List
    Write-Host 'Import completed; duplicate content was rejected and Envers recorded csv-import.'
}
finally {
    if ($csvPath -and (Test-Path -LiteralPath $csvPath)) { Remove-Item -LiteralPath $csvPath -Force }
    Pop-Location
}
