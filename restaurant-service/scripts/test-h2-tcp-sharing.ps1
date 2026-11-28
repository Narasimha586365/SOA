param(
    [ValidateRange(1024, 65535)]
    [int]$Port = 19345
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$backupDb = Join-Path $root 'backups\restaurant-db-task1-20261126-182501\quickbite-restaurant.mv.db'
$restaurantJar = Join-Path $root 'restaurant-service\target\restaurant-service-1.0.0.jar'
$migrationPath = Join-Path $root 'restaurant-service\db\migration\001_add_restaurant_owner_user_id.sql'
$java = (Get-Command java -ErrorAction Stop).Source
$testDir = Join-Path $env:TEMP ('demandbite-h2-tcp-test-' + [guid]::NewGuid().ToString('N'))
$server = $null
$tcpTestPassed = $false
$shutdownPassword = [guid]::NewGuid().ToString('N')

if (-not (Test-Path -LiteralPath $backupDb)) { throw "Accepted backup is missing: $backupDb" }
if (-not (Test-Path -LiteralPath $restaurantJar)) { throw "Restaurant Service jar is missing: $restaurantJar" }
if (-not (Test-Path -LiteralPath $migrationPath)) { throw "Migration SQL is missing: $migrationPath" }

New-Item -ItemType Directory -Path $testDir | Out-Null
Copy-Item -LiteralPath $backupDb -Destination $testDir

Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead($restaurantJar)
try {
    $h2Entry = $archive.Entries | Where-Object { $_.FullName -match '^BOOT-INF/lib/h2-[^/]+\.jar$' } | Select-Object -First 1
    if (-not $h2Entry) { throw 'The Restaurant Service jar does not contain the H2 runtime jar.' }
    $h2Jar = Join-Path $testDir 'h2-server.jar'
    $sourceStream = $h2Entry.Open()
    try {
        $destinationStream = [System.IO.File]::Create($h2Jar)
        try { $sourceStream.CopyTo($destinationStream) } finally { $destinationStream.Dispose() }
    } finally {
        $sourceStream.Dispose()
    }
} finally {
    $archive.Dispose()
}

$databaseBase = Join-Path $testDir 'quickbite-restaurant'
$embeddedUrl = 'jdbc:h2:file:' + ($databaseBase -replace '\\', '/')
$lastTcpError = '(none yet)'

function Invoke-H2Sql {
    param([string]$Url, [string]$Sql)
    $output = & $java -cp $h2Jar org.h2.tools.Shell -url $Url -user sa -password '' -sql $Sql 2>&1
    $text = $output -join [Environment]::NewLine
    if ($LASTEXITCODE -ne 0 -or $text -match '(?m)^Error:') { throw "H2 SQL failed: $text" }
    return $text
}

function Get-H2Count {
    param([string]$Output)
    $match = [regex]::Match($Output, '(?m)^\s*(\d+)\s*$')
    if (-not $match.Success) { throw "Could not read a count from H2 output: $Output" }
    return [long]::Parse($match.Groups[1].Value)
}

function Get-ListeningEndpoints {
    param([int]$ListenPort)
    $netstat = (Get-Command netstat.exe -ErrorAction Stop).Source
    foreach ($line in (& $netstat -ano -p tcp 2>$null)) {
        if ($line -match '^\s*TCP\s+(\S+)\s+\S+\s+LISTENING\s+\d+') {
            $endpoint = $Matches[1]
            if ($endpoint -match (':' + $ListenPort + '$')) { $endpoint }
        }
    }
}

try {
    $beforeRestaurantCount = Get-H2Count (Invoke-H2Sql $embeddedUrl 'SELECT COUNT(*) FROM restaurants;')
    $beforeMenuCount = Get-H2Count (Invoke-H2Sql $embeddedUrl 'SELECT COUNT(*) FROM menu_items;')

    $migration = Get-Content -LiteralPath $migrationPath -Raw
    Invoke-H2Sql $embeddedUrl $migration | Out-Null
    Invoke-H2Sql $embeddedUrl $migration | Out-Null
    $column = Invoke-H2Sql $embeddedUrl "SELECT COLUMN_NAME, IS_NULLABLE, DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME='RESTAURANTS' AND COLUMN_NAME='OWNER_USER_ID';"
    if ($column -notmatch 'OWNER_USER_ID' -or $column -notmatch 'YES' -or $column -notmatch 'BIGINT') {
        throw "Migration did not produce the expected nullable BIGINT column: $column"
    }

    $afterRestaurantCount = Get-H2Count (Invoke-H2Sql $embeddedUrl 'SELECT COUNT(*) FROM restaurants;')
    $afterMenuCount = Get-H2Count (Invoke-H2Sql $embeddedUrl 'SELECT COUNT(*) FROM menu_items;')
    if ($beforeRestaurantCount -ne $afterRestaurantCount -or $beforeMenuCount -ne $afterMenuCount) {
        throw "Row counts changed during migration. Restaurants: $beforeRestaurantCount -> $afterRestaurantCount; menu items: $beforeMenuCount -> $afterMenuCount"
    }

    $clientUrl = "jdbc:h2:tcp://127.0.0.1:$Port/quickbite-restaurant"
    $serverOut = Join-Path $testDir 'h2-server.log'
    $serverErr = Join-Path $testDir 'h2-server.error.log'
    if (@(Get-ListeningEndpoints $Port).Count -gt 0) {
        throw "Test port $Port is already in use; choose another -Port."
    }
    $serverArgs = @(
        '-Dh2.bindAddress=127.0.0.1',
        '-cp', ('"' + $h2Jar + '"'),
        'org.h2.tools.Server',
        '-tcp',
        '-tcpPort', "$Port",
        '-baseDir', ('"' + $testDir + '"'),
        '-ifExists',
        '-tcpPassword', $shutdownPassword
    )
    $displayArgs = @($serverArgs | ForEach-Object { if ($_ -eq $shutdownPassword) { '<redacted>' } else { $_ } })
    Write-Host "Java executable: $java"
    Write-Host "H2 server jar: $h2Jar (exists: $(Test-Path -LiteralPath $h2Jar); bytes: $((Get-Item -LiteralPath $h2Jar).Length))"
    Write-Host "H2 server arguments: $($displayArgs -join ' ')"
    Write-Host "H2 JDBC URL: $clientUrl"
    Write-Host "H2 database base directory: $testDir"
    $server = Start-Process -FilePath $java -ArgumentList $serverArgs -WorkingDirectory $testDir -WindowStyle Hidden -PassThru -RedirectStandardOutput $serverOut -RedirectStandardError $serverErr
    Write-Host "H2 server process ID: $($server.Id)"

    $deadline = (Get-Date).AddSeconds(30)
    $listenerReady = $false
    $serverBannerSeen = $false
    while ((Get-Date) -lt $deadline) {
        $server.Refresh()
        $startupErrorText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
        $listeners = @(Get-ListeningEndpoints $Port)
        if ($listeners -contains "127.0.0.1:$Port") {
            if (@($listeners | Where-Object { $_ -ne "127.0.0.1:$Port" }).Count -gt 0) {
                throw "H2 TCP listener includes a non-loopback address: $($listeners -join ', ')"
            }
            $listenerReady = $true
            Write-Host "netstat confirmed H2 listener before any TCP JDBC connection: $($listeners -join ', ')"
            break
        }
        $serverOutText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
        if ($serverOutText -match "TCP server running at tcp://localhost:$Port \(only local connections\)") {
            $serverBannerSeen = $true
            $listenerReady = $true
            Write-Warning "netstat has no visible listener row on port $Port, but H2 stdout reports the loopback-only TCP server is running. This status was captured before any TCP JDBC connection."
            break
        }
        if ($startupErrorText -match 'Exception opening port') {
            $exitCode = if ($server.HasExited) { $server.ExitCode } else { '(still running; no exit code)' }
            $outText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
            $endpoints = $listeners -join ', '
            throw "H2 TCP server startup failed before listening. Exit code: $exitCode. netstat listeners on port $($Port): $endpoints. stdout: $outText stderr: $startupErrorText"
        }
        if ($server.HasExited) {
            $exitCode = $server.ExitCode
            $outText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
            $errText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
            $endpoints = $listeners -join ', '
            throw "H2 TCP server exited before listening. Exit code: $exitCode. netstat listeners on port $($Port): $endpoints. stdout: $outText stderr: $errText"
        }
        Start-Sleep -Milliseconds 500
    }
    if ($listenerReady) {
        $server.Refresh()
        $processStatus = if ($server.HasExited) { "Exited with code $($server.ExitCode)" } else { 'Running; no natural exit code' }
        $outText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
        $errText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
        Write-Host "H2 process status before clients: $processStatus"
        Write-Host "H2 stdout before clients: $outText"
        Write-Host "H2 stderr before clients: $errText"
    }
    if (-not $listenerReady) {
        $server.Refresh()
        $exitCode = if ($server.HasExited) { $server.ExitCode } else { '(still running; no exit code)' }
        $listeners = @(Get-ListeningEndpoints $Port)
        $outText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
        $errText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
        throw "H2 TCP server did not report a listener within 30 seconds. Exit code: $exitCode. netstat listeners on port $($Port): $($listeners -join ', '). stdout: $outText stderr: $errText"
    }

    $deadline = (Get-Date).AddSeconds(30)
    $healthy = $false
    while ((Get-Date) -lt $deadline) {
        $server.Refresh()
        $startupErrorText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
        if ($startupErrorText -match 'Exception opening port' -and @(Get-ListeningEndpoints $Port).Count -eq 0) {
            $exitCode = if ($server.HasExited) { $server.ExitCode } else { '(still running; no exit code)' }
            $outText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
            $endpoints = @(Get-ListeningEndpoints $Port) -join ', '
            throw "H2 TCP server startup failed before listening. Exit code: $exitCode. netstat listeners on port $($Port): $endpoints. stdout: $outText stderr: $startupErrorText"
        }
        if ($server.HasExited) {
            $exitCode = $server.ExitCode
            $outText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
            $errText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
            $endpoints = @(Get-ListeningEndpoints $Port) -join ', '
            throw "H2 TCP server exited before becoming healthy. Exit code: $exitCode. netstat listeners on port $($Port): $endpoints. stdout: $outText stderr: $errText"
        }
        try {
            $probe = Invoke-H2Sql $clientUrl 'CALL DATABASE_PATH();'
            $expectedPath = [regex]::Escape(([IO.Path]::GetFullPath($databaseBase)).Replace('\', '/'))
            if ($probe -match $expectedPath) { $healthy = $true; break }
        } catch {
            $lastTcpError = $_.Exception.Message
            Start-Sleep -Milliseconds 500
        }
        Start-Sleep -Milliseconds 500
    }
    if (-not $healthy) {
        $server.Refresh()
        $exitCode = if ($server.HasExited) { $server.ExitCode } else { '(still running; no exit code)' }
        $endpoints = @(Get-ListeningEndpoints $Port) -join ', '
        $outText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
        $errText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
        throw "H2 TCP health check timed out. Exit code: $exitCode. netstat listeners on port $($Port): $endpoints. Last JDBC error: $lastTcpError. stdout: $outText stderr: $errText"
    }

    $listeners = @(Get-ListeningEndpoints $Port)
    if ($listeners -notcontains "127.0.0.1:$Port") {
        if (-not $serverBannerSeen) {
            throw "H2 TCP listener was not bound to 127.0.0.1. Endpoints: $($listeners -join ', ')"
        }
        Write-Warning "netstat still has no listener row after JDBC health succeeded; H2 stdout and the loopback-only JDBC URL are the available listener evidence."
    }
    if (@($listeners | Where-Object { $_ -ne "127.0.0.1:$Port" }).Count -gt 0) {
        throw "H2 TCP listener is bound to a non-loopback address: $($listeners -join ', ')"
    }

    $marker = [guid]::NewGuid().ToString('N')
    Invoke-H2Sql $clientUrl 'CREATE TABLE tcp_sharing_probe (marker VARCHAR(40) PRIMARY KEY);' | Out-Null
    Invoke-H2Sql $clientUrl "INSERT INTO tcp_sharing_probe(marker) VALUES('$marker');" | Out-Null
    $secondClient = Invoke-H2Sql $clientUrl "SELECT COUNT(*) AS visible_to_second_client FROM tcp_sharing_probe WHERE marker='$marker';"
    if ($secondClient -notmatch '(?m)^\s*1\s*$') { throw "Second TCP client could not read the first client's write: $secondClient" }
    Write-Host "Client A wrote marker: $marker"
    Write-Host "Client B query output: $secondClient"
    Write-Host 'Client B verified one matching row written by Client A.'

    Write-Host 'PASS: the nullable migration applied twice to a disposable copy and retained the source row counts.'
    Write-Host 'PASS: separate H2 Shell client processes shared one H2 TCP database.'
    Write-Host 'PASS: the H2 TCP listener was bound only to loopback.'
    Write-Host "Disposable test database and logs: $testDir"
    $tcpTestPassed = $true
} finally {
    if ($server -and -not $server.HasExited) {
        $shutdownOutput = & $java -cp $h2Jar org.h2.tools.Server -tcpShutdown "tcp://127.0.0.1:$Port" -tcpPassword $shutdownPassword 2>&1
        $shutdownExitCode = $LASTEXITCODE
        if (-not $server.WaitForExit(10000)) {
            $serverOutText = Get-Content -LiteralPath $serverOut -Raw -ErrorAction SilentlyContinue
            $serverErrText = Get-Content -LiteralPath $serverErr -Raw -ErrorAction SilentlyContinue
            Write-Warning "H2 shutdown did not exit naturally. Shutdown utility exit code: $shutdownExitCode; output: $($shutdownOutput -join [Environment]::NewLine); server stdout: $serverOutText; server stderr: $serverErrText; process remained running."
            Stop-Process -Id $server.Id -Force -ErrorAction SilentlyContinue
            Write-Warning 'The test-only H2 server required a force-stop. The original database was not used.'
        } else {
            Write-Host "H2 server stopped gracefully. Shutdown utility exit code: $shutdownExitCode; output: $($shutdownOutput -join [Environment]::NewLine)"
        }
    }
}

if ($tcpTestPassed) { exit 0 }
exit 1
