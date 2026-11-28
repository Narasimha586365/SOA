# ============================================================================
#  DemandBite - start the complete SOA system (PS014, Review 1)
#  Usage:  powershell -ExecutionPolicy Bypass -File .\start-all.ps1
#          add -RestaurantDatabaseMode Legacy to use the original file + 8085 memory DB
#          add -DatabaseMode H2         to use legacy H2 databases (default: Postgres)
#
#  Starts, in this order:
#     1. EUREKA-SERVER      :8761   (service registry)
#     2. RESTAURANT H2 TCP  :9123   (only in H2 mode; skipped for Postgres)
#     3. AUTH-SERVICE       :8081
#     4. RESTAURANT-SERVICE :8082
#     5. RESTAURANT-SERVICE :8085   (same database for load-balancing)
#     6. ORDER-SERVICE      :8083
#     7. PAYMENT-SERVICE    :8084
#     8. API-GATEWAY        :8080   (single entry point, lb:// routing)
#     9. REACT FRONTEND     :5173   (Vite dev server)
#
#  Every backend writes its own console output to .\logs\<service>.log and
#  .\logs\<service>.error.log - the terminal only shows short status lines.
#  Stop everything later with:  .\stop-all.ps1
# ============================================================================

param(
    [ValidateSet('Shared', 'Legacy')]
    [string]$RestaurantDatabaseMode = 'Shared',
    [ValidateSet('Postgres', 'H2')]
    [string]$DatabaseMode = 'Postgres'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'   # keep the startup output clean

$root      = $PSScriptRoot
$logDir    = Join-Path $root 'logs'
$frontend  = Join-Path $root 'FRONTEND'
$pidFile   = Join-Path $logDir 'service-pids.json'
$frontendPort = 5173     # Vite dev server (not a Spring Boot service, so it is not in $services)
$h2TcpPort = 9123
$restaurantDbDir = Join-Path $root 'restaurant-service\data\shared'
$restaurantDbBase = Join-Path $restaurantDbDir 'quickbite-restaurant'
$restaurantJdbcUrl = "jdbc:h2:tcp://127.0.0.1:$h2TcpPort/quickbite-restaurant"
$h2ServerJar = Join-Path $root 'restaurant-service\target\h2-server\h2-server.jar'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

# ---------------------------------------------------------------------------
#  Services (order matters: Eureka first, API Gateway last)
# ---------------------------------------------------------------------------
$services = @(
    @{ Name = 'eureka-server';      Jar = 'eureka-server\target\eureka-server-1.0.0.jar';           Port = 8761; Label = 'Eureka Server' },
    @{ Name = 'auth-service';       Jar = 'auth-service\target\auth-service-1.0.0.jar';             Port = 8081; Label = 'Auth Service';       Arguments = @('--spring.profiles.active=postgres') },
    @{ Name = 'restaurant-service'; Jar = 'restaurant-service\target\restaurant-service-1.0.0.jar'; Port = 8082; Label = 'Restaurant Service'; Arguments = @('--spring.profiles.active=postgres') },
    @{ Name = 'order-service';      Jar = 'order-service\target\order-service-1.0.0.jar';           Port = 8083; Label = 'Order Service';       Arguments = @('--spring.profiles.active=postgres') },
    @{ Name = 'payment-service';    Jar = 'payment-service\target\payment-service-1.0.0.jar';       Port = 8084; Label = 'Payment Service';     Arguments = @('--spring.profiles.active=postgres') },
    @{ Name = 'api-gateway';        Jar = 'api-gateway\target\api-gateway-1.0.0.jar';               Port = 8080; Label = 'API Gateway' }
)
$restaurantService8085 = @{
    Name = 'restaurant-service-8085'; Jar = 'restaurant-service\target\restaurant-service-1.0.0.jar'
    Port = 8085; Label = 'Restaurant Service (8085)'
    Arguments = @('--server.port=8085', '--spring.datasource.url=jdbc:h2:mem:quickbite-restaurant-8085;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE')
}

if ($RestaurantDatabaseMode -eq 'Shared') {
    $sharedRestaurantArguments = @(
        '--spring.profiles.active=postgres',
        '--spring.jpa.hibernate.ddl-auto=validate'
    )
    $services[2].Arguments = $sharedRestaurantArguments
    $restaurantService8085.Arguments = @('--server.port=8085') + $sharedRestaurantArguments
}

$expectedApps = @('API-GATEWAY', 'AUTH-SERVICE', 'RESTAURANT-SERVICE', 'ORDER-SERVICE', 'PAYMENT-SERVICE')

# ---------------------------------------------------------------------------
#  Helpers
# ---------------------------------------------------------------------------

function Get-JavaExecutable {
    $java = (Get-Command java -ErrorAction SilentlyContinue).Source
    if (-not $java -and $env:JAVA_HOME) { $java = Join-Path $env:JAVA_HOME 'bin\java.exe' }
    if (-not $java) {
        throw 'Java was not found. Install JDK 17 and add it to PATH (or set JAVA_HOME), then run start-all.ps1 again.'
    }
    return $java
}

function Get-ServicePort {
    # Reads a port from the $services table above so the printed URLs can never drift away
    # from the real configuration.
    param([string]$Name)
    $service = @(@($services) + @($restaurantService8085) | Where-Object { $_.Name -eq $Name })[0]
    return $service.Port
}

function Test-PortOpen {
    param([int]$Port)
    $netstat = Get-Command 'netstat.exe' -ErrorAction SilentlyContinue
    if (-not $netstat) {
        throw "Unable to verify whether port $Port is available: netstat.exe was not found."
    }

    $output = @(& $netstat.Source -ano -p TCP 2>&1)
    $exitCode = $LASTEXITCODE
    if ($exitCode -ne 0) {
        throw "Unable to verify whether port $Port is available: netstat.exe exited with code $exitCode."
    }

    $lines = @($output | ForEach-Object { [string]$_ })
    $headerIndex = -1
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match '^\s*Proto\s+Local Address\s+Foreign Address\s+State\s+PID\s*$') {
            $headerIndex = $i
            break
        }
    }
    if ($headerIndex -lt 0) {
        throw "Unable to verify whether port $Port is available: netstat.exe output did not contain the expected TCP table header."
    }

    $portOccupied = $false
    for ($i = $headerIndex + 1; $i -lt $lines.Count; $i++) {
        $line = $lines[$i]
        if ([string]::IsNullOrWhiteSpace($line) -or $line -match '^\s*(?:[- ]+)?\s*$') { continue }

        if ($line -notmatch '^\s*TCP\s+(?<local>\S+)\s+(?<foreign>\S+)\s+(?<state>\S+)\s+(?<pid>\d+)\s*$') {
            throw "Unable to verify whether port $Port is available: netstat.exe returned an unrecognized TCP row: $line"
        }
        $localAddress = $Matches.local
        $connectionState = $Matches.state
        if ($localAddress -notmatch ':(?<localPort>\d+)$') {
            throw "Unable to verify whether port $Port is available: netstat.exe returned an unrecognized Local Address: $localAddress"
        }

        if ([int]$Matches.localPort -eq $Port -and $connectionState -ceq 'LISTENING') {
            $portOccupied = $true
        }
    }

    return $portOccupied
}

function Show-LogTail {
    param([string]$Name, [int]$Lines = 12)
    foreach ($file in @((Join-Path $logDir "$Name.error.log"), (Join-Path $logDir "$Name.log"))) {
        if ((Test-Path $file) -and (Get-Item $file).Length -gt 0) {
            Write-Host ("      last lines of logs\{0}:" -f (Split-Path $file -Leaf)) -ForegroundColor DarkGray
            Get-Content $file -Tail $Lines | ForEach-Object { Write-Host "        $_" -ForegroundColor DarkGray }
        }
    }
}

function Build-MissingBackends {
    # Builds ONLY the modules whose jar is missing, one at a time, BEFORE anything is started.
    # A single module is built instead of the whole reactor so that jars which are still locked
    # by services running from an earlier session are never overwritten (Windows file locks).
    $wrapper = Join-Path $root 'mvnw.cmd'
    $allServices = @($services) + @($restaurantService8085)
    $missing = @($allServices | Group-Object Jar | ForEach-Object { $_.Group[0] } |
        Where-Object { -not (Test-Path (Join-Path $root $_.Jar)) })
    if ($missing.Count -eq 0) { return }

    if (-not (Test-Path $wrapper)) {
        throw ("Missing jar(s): " + (($missing | ForEach-Object { $_.Jar }) -join ', ') +
               "`n  and the Maven Wrapper mvnw.cmd was not found either. Run .\build-all.ps1 first.")
    }

    Write-Host ''
    Write-Host ' Some modules are not built yet - running the Maven Wrapper for them first ...' -ForegroundColor Yellow
    foreach ($service in $missing) {
        $moduleDir = Split-Path (Split-Path $service.Jar -Parent) -Parent
        $buildLog  = Join-Path $logDir ("build-{0}.log" -f $service.Name)
        Write-Host ("   building {0} ..." -f $service.Name) -ForegroundColor Yellow
        & $wrapper -B -f (Join-Path $root (Join-Path $moduleDir 'pom.xml')) -DskipTests package *> $buildLog
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path (Join-Path $root $service.Jar))) {
            Write-Host ("  [FAILED] the Maven build of {0} did not produce {1}" -f $service.Name, $service.Jar) -ForegroundColor Red
            Write-Host ("  inspect: logs\build-{0}.log" -f $service.Name) -ForegroundColor Red
            Get-Content $buildLog -Tail 30 -ErrorAction SilentlyContinue |
                ForEach-Object { Write-Host "        $_" -ForegroundColor DarkGray }
            throw ("Cannot start {0}: its jar is missing." -f $service.Name)
        }
    }
    Write-Host ' Missing modules built.' -ForegroundColor Green
}

function Get-H2ServerJar {
    $sourceJar = Join-Path $root 'restaurant-service\target\restaurant-service-1.0.0.jar'
    if (-not (Test-Path -LiteralPath $sourceJar)) { throw "Missing Restaurant Service jar: $sourceJar" }

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::OpenRead($sourceJar)
    try {
        $entry = $archive.Entries | Where-Object { $_.FullName -match '^BOOT-INF/lib/h2-[^/]+\.jar$' } | Select-Object -First 1
        if (-not $entry) { throw 'The Restaurant Service jar does not contain the H2 runtime jar.' }
        $entryVersion = [regex]::Match($entry.FullName, '^BOOT-INF/lib/h2-(?<version>[^/]+)\.jar$')
        if (-not $entryVersion.Success) {
            throw 'The Restaurant Service H2 runtime jar has an unrecognized versioned name.'
        }
        $script:h2Version = $entryVersion.Groups['version'].Value

        if (Test-Path -LiteralPath $h2ServerJar) {
            if ((Get-Item -LiteralPath $h2ServerJar).Length -ne $entry.Length) {
                throw "The extracted H2 server jar has an unexpected size: $h2ServerJar"
            }
            return $h2ServerJar
        }

        $destinationDir = Split-Path -Parent $h2ServerJar
        New-Item -ItemType Directory -Force -Path $destinationDir | Out-Null
        $sourceStream = $entry.Open()
        try {
            $destinationStream = [System.IO.File]::Create($h2ServerJar)
            try { $sourceStream.CopyTo($destinationStream) } finally { $destinationStream.Dispose() }
        } finally {
            $sourceStream.Dispose()
        }
        if ((Get-Item -LiteralPath $h2ServerJar).Length -ne $entry.Length) {
            throw 'The extracted H2 server jar failed its length check.'
        }
        return $h2ServerJar
    } finally {
        $archive.Dispose()
    }
}

function Test-RestaurantTcpDatabase {
    $script:restaurantTcpHealthError = $null
    if (-not (Test-PortOpen $h2TcpPort)) {
        $script:restaurantTcpHealthError = "No TCP listener is available on port $h2TcpPort yet."
        return $false
    }

    $versionOutput = @(& $script:java -cp $script:h2ServerJar org.h2.tools.Shell -url $restaurantJdbcUrl -user sa -password '' -sql 'SELECT H2VERSION();' 2>&1)
    $versionExitCode = $LASTEXITCODE
    $versionResult = $versionOutput -join [Environment]::NewLine
    if ($versionExitCode -ne 0 -or $versionResult -match '(?m)^Error:') {
        $script:restaurantTcpHealthError = "H2 version query failed: $versionResult"
        return $false
    }
    $versionRows = @($versionOutput | ForEach-Object { ([string]$_).Trim() } | Where-Object {
        $_ -and $_ -ne 'H2VERSION()' -and $_ -notmatch '^\(\d+\s+rows?,'
    })
    if ($versionRows.Count -ne 1) {
        $script:restaurantTcpHealthError = "H2 version query returned an unexpected result: $versionResult"
        return $false
    }
    if ($versionRows[0] -cne $script:h2Version) {
        $script:restaurantTcpHealthError = "The H2 TCP server reports version $($versionRows[0]); the bundled Restaurant Service H2 version is $script:h2Version."
        return $false
    }

    $output = @(& $script:java -cp $script:h2ServerJar org.h2.tools.Shell -url $restaurantJdbcUrl -user sa -password '' -sql 'SELECT DATABASE_PATH();' 2>&1)
    $pathExitCode = $LASTEXITCODE
    $result = $output -join [Environment]::NewLine
    if ($pathExitCode -ne 0 -or $result -match '(?m)^Error:') {
        $script:restaurantTcpHealthError = "H2 DATABASE_PATH() query failed on server version $($versionRows[0]): $result"
        return $false
    }

    $pathRows = @($output | ForEach-Object { ([string]$_).Trim() } | Where-Object {
        $_ -and $_ -ne 'DATABASE_PATH()' -and $_ -notmatch '^\(\d+\s+rows?,'
    })
    if ($pathRows.Count -ne 1) {
        $script:restaurantTcpHealthError = "H2 DATABASE_PATH() returned an unexpected result: $result"
        return $false
    }

    try {
        $actualPath = [System.IO.Path]::GetFullPath($pathRows[0].Trim('"')).TrimEnd([char[]]@(92, 47))
        $expectedPath = [System.IO.Path]::GetFullPath($restaurantDbBase).TrimEnd([char[]]@(92, 47))
        if (-not [string]::Equals($actualPath, $expectedPath, [System.StringComparison]::OrdinalIgnoreCase)) {
            $script:restaurantTcpHealthError = "H2 database path mismatch. Expected '$expectedPath'; server reports '$actualPath'."
            return $false
        }
        return $true
    } catch {
        $script:restaurantTcpHealthError = "Could not normalize the H2 database path '$($pathRows[0])': $($_.Exception.Message)"
        return $false
    }
}

function Start-RestaurantTcpDatabase($Pids) {
    if (-not (Test-Path -LiteralPath "$restaurantDbBase.mv.db")) {
        throw "The prepared shared Restaurant database is missing: $restaurantDbBase.mv.db"
    }

    $script:h2ServerJar = Get-H2ServerJar
    if (Test-PortOpen $h2TcpPort) {
        if (Test-RestaurantTcpDatabase) {
            Write-Host "Reusing healthy Restaurant H2 TCP server on port $h2TcpPort." -ForegroundColor Yellow
            return $true
        }
        throw "Port $h2TcpPort is already in use, but its H2 server/database identity check failed: $script:restaurantTcpHealthError"
    }

    $outLog = Join-Path $logDir 'restaurant-h2-tcp.log'
    $errLog = Join-Path $logDir 'restaurant-h2-tcp.error.log'
    Remove-Item $outLog, $errLog -Force -ErrorAction SilentlyContinue
    $arguments = @(
        '-Dh2.bindAddress=127.0.0.1',
        '-cp', "`"$script:h2ServerJar`"",
        'org.h2.tools.Server',
        '-tcp',
        '-tcpPort', "$h2TcpPort",
        '-baseDir', "`"$restaurantDbDir`"",
        '-ifExists'
    )
    $process = Start-Process -FilePath $script:java -ArgumentList $arguments -WorkingDirectory $root `
        -WindowStyle Hidden -PassThru -RedirectStandardOutput $outLog -RedirectStandardError $errLog
    $Pids['restaurant-h2-tcp'] = $process.Id

    $deadline = (Get-Date).AddSeconds(30)
    while ((Get-Date) -lt $deadline) {
        $process.Refresh()
        if ($process.HasExited) {
            Show-LogTail 'restaurant-h2-tcp'
            throw "Restaurant H2 TCP server exited with code $($process.ExitCode)."
        }
        if (Test-RestaurantTcpDatabase) {
            Write-Host "Started Restaurant H2 TCP server on 127.0.0.1:$h2TcpPort and verified the shared database path." -ForegroundColor Green
            return $true
        }
        Start-Sleep -Milliseconds 500
    }

    & $script:java -cp $script:h2ServerJar org.h2.tools.Server -tcpShutdown "tcp://127.0.0.1:$h2TcpPort" *> $null
    if (-not $process.WaitForExit(8000)) {
        Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
    }
    Show-LogTail 'restaurant-h2-tcp'
    throw "Restaurant H2 TCP server did not pass its database identity check within 30 seconds. Last check: $script:restaurantTcpHealthError"
}

function Start-BackendService {
    # NOTE: $Pids must stay untyped - typing it as [hashtable] would coerce the ordered
    # dictionary into a copy and the recorded PIDs would be lost.
    param([hashtable]$Service, $Pids)

    if (Test-PortOpen $Service.Port) {
        Write-Host ("Already listening on port {0}; skipping {1} to avoid a duplicate process." -f $Service.Port, $Service.Label) -ForegroundColor Yellow
        return $null
    }

    $jarPath = Join-Path $root $Service.Jar
    if (-not (Test-Path $jarPath)) { throw "Missing jar: $jarPath - run .\build-all.ps1 first." }
    $workingDir = Split-Path (Split-Path $jarPath -Parent) -Parent
    $outLog     = Join-Path $logDir "$($Service.Name).log"
    $errLog     = Join-Path $logDir "$($Service.Name).error.log"
    Remove-Item $outLog, $errLog -Force -ErrorAction SilentlyContinue

    $arguments = @('-jar', "`"$jarPath`"")
    if ($Service.Arguments) { $arguments += $Service.Arguments }
    $process = Start-Process -FilePath $script:java -ArgumentList $arguments `
        -WorkingDirectory $workingDir -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput $outLog -RedirectStandardError $errLog

    $Pids[$Service.Name] = $process.Id
    return $process
}

function Wait-ForBackend {
    param([hashtable]$Service, $Process, [int]$TimeoutSeconds = 150)

    if ($null -eq $Process) {
        if (Test-PortOpen $Service.Port) { return $true }
        Write-Host ("  [FAILED] {0} was not started and port {1} is not listening." -f $Service.Label, $Service.Port) -ForegroundColor Red
        return $false
    }

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $Process.Refresh()
        if ($Process.HasExited) {
            Write-Host ("  [FAILED] {0} stopped with exit code {1}" -f $Service.Label, $Process.ExitCode) -ForegroundColor Red
            Write-Host ("  inspect: logs\{0}.log and logs\{0}.error.log" -f $Service.Name) -ForegroundColor Red
            Show-LogTail $Service.Name
            return $false
        }
        if (Test-PortOpen $Service.Port) {
            # The URL of this service is already in the startup header - one clean line here.
            Write-Host ('Started {0}' -f $Service.Label) -ForegroundColor Green
            return $true
        }
        Start-Sleep -Milliseconds 750
    }

    Write-Host ("  [FAILED] {0} did not open port {1} within {2}s" -f $Service.Label, $Service.Port, $TimeoutSeconds) -ForegroundColor Red
    Write-Host ("  inspect: logs\{0}.log and logs\{0}.error.log" -f $Service.Name) -ForegroundColor Red
    Show-LogTail $Service.Name
    return $false
}

function Get-RegisteredApps {
    try {
        $content = (Invoke-WebRequest -Uri 'http://localhost:8761/eureka/apps' `
                -Headers @{ Accept = 'application/json' } -UseBasicParsing -TimeoutSec 5).Content
        # -CaseSensitive is required: the JSON also carries the Eureka data-centre name "MyOwn",
        # which is not a registered application.
        return @(($content | Select-String -Pattern '"name":"([A-Z0-9-]+)"' -AllMatches -CaseSensitive).Matches |
            ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
    } catch {
        return @()
    }
}

function Test-RestaurantInstanceRegistered {
    param([int]$Port)
    try {
        $registry = Invoke-RestMethod -Uri 'http://localhost:8761/eureka/apps' `
            -Headers @{ Accept = 'application/json' } -TimeoutSec 5
        $applications = @($registry.applications.application | Where-Object { $_.name -eq 'RESTAURANT-SERVICE' })
        $instances = @($applications | ForEach-Object { @($_.instance) })
        return @($instances | Where-Object {
            $instancePort = [int]$_.port.'$'
            $_.status -eq 'UP' -and $instancePort -eq $Port
        }).Count -gt 0
    } catch {
        return $false
    }
}

# ---------------------------------------------------------------------------
#  Startup header - a clean list of every service and its URL.
#  The ports are read from the $services table above, so the list cannot drift
#  away from the real configuration.
# ---------------------------------------------------------------------------
Write-Host ''
Write-Host 'Starting services...'
Write-Host ''
$displayNames = [ordered]@{
    'eureka-server'      = 'Eureka Server'
    'api-gateway'        = 'API Gateway'
    'auth-service'       = 'Auth Service'
    'restaurant-service' = 'Restaurant Service'
    'restaurant-service-8085' = 'Restaurant Service (8085)'
    'order-service'      = 'Order Service'
    'payment-service'    = 'Payment Service'
}
foreach ($name in $displayNames.Keys) {
    Write-Host ('{0,-18} : http://localhost:{1}' -f $displayNames[$name], (Get-ServicePort $name))
}
Write-Host ('{0,-18} : 127.0.0.1:{1} (H2 TCP)' -f 'Restaurant DB', $h2TcpPort)
Write-Host ('{0,-18} : http://localhost:{1}' -f 'Frontend', $frontendPort)
if ($DatabaseMode -eq 'H2') {
    Write-Host ('{0,-18} : 127.0.0.1:{1} (H2 TCP)' -f 'Restaurant DB', $h2TcpPort)
} else {
    Write-Host ('{0,-18} : PostgreSQL localhost:5432' -f 'Database')
}
Write-Host ''

$script:java = Get-JavaExecutable
$pids   = [ordered]@{}
$failed = @()

if ($RestaurantDatabaseMode -eq 'Shared' -and (Test-PortOpen 8082 -or Test-PortOpen 8085)) {
    throw 'A Restaurant Service is already listening on port 8082 or 8085. Stop the existing instances first so both can be restarted with the shared TCP database settings.'
}

# Build any module whose jar is missing before the first service is started.
Build-MissingBackends

# ---------------------------------------------------------------------------
#  1. Eureka Server
# ---------------------------------------------------------------------------
$eureka = Start-BackendService $services[0] $pids
if (-not (Wait-ForBackend $services[0] $eureka)) { $failed += 'eureka-server' }

if ($failed -notcontains 'eureka-server' -and $RestaurantDatabaseMode -eq 'Shared' -and $DatabaseMode -eq 'H2') {
    try {
        Start-RestaurantTcpDatabase $pids | Out-Null
    } catch {
        Write-Host ("  [FAILED] Restaurant database prerequisite: {0}" -f $_.Exception.Message) -ForegroundColor Red
        $failed += 'restaurant-h2-tcp'
    }
}

# ---------------------------------------------------------------------------
#  2-5. Microservices
# ---------------------------------------------------------------------------
if ($failed.Count -eq 0) {
    foreach ($service in $services[1..4]) {
        $process = Start-BackendService $service $pids
        if (-not (Wait-ForBackend $service $process)) { $failed += $service.Name }
        if ($service.Name -eq 'restaurant-service') {
            $secondRestaurant = Start-BackendService $restaurantService8085 $pids
            if (-not (Wait-ForBackend $restaurantService8085 $secondRestaurant)) { $failed += $restaurantService8085.Name }
        }
        Start-Sleep -Seconds 1
    }
} else {
    Write-Host '  skipping the microservices because a startup prerequisite failed.' -ForegroundColor Red
}

# ---------------------------------------------------------------------------
#  6. API Gateway
# ---------------------------------------------------------------------------
if ($failed.Count -eq 0) {
    $gateway = Start-BackendService $services[5] $pids
    if (-not (Wait-ForBackend $services[5] $gateway)) { $failed += 'api-gateway' }
}

# ---------------------------------------------------------------------------
#  7. React / Vite frontend
# ---------------------------------------------------------------------------
function Test-FrontendReady {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:$frontendPort/" `
            -UseBasicParsing -TimeoutSec 2 -ErrorAction Stop
        return ([int]$response.StatusCode -eq 200 -and $response.Content -match '<div id="root"')
    } catch {
        return $false
    }
}

function Start-Frontend {
    if (Test-FrontendReady) {
        Write-Host ("Already listening on port {0}; skipping frontend to avoid a duplicate process." -f $frontendPort) -ForegroundColor Yellow
        return $true
    }
    if (Test-PortOpen $frontendPort) {
        Write-Host ("  [FAILED] port {0} is occupied but is not serving the DemandBite frontend." -f $frontendPort) -ForegroundColor Red
        return $false
    }
    if (-not (Test-Path $frontend)) {
        Write-Host '  [FAILED] the folder FRONTEND was not found.' -ForegroundColor Red
        return $false
    }

    $npm = (Get-Command npm.cmd -ErrorAction SilentlyContinue).Source
    if (-not $npm) { $npm = (Get-Command npm -ErrorAction SilentlyContinue).Source }
    if (-not $npm) {
        Write-Host '  [FAILED] npm was not found. Install Node.js LTS (it includes npm) and run start-all.ps1 again.' -ForegroundColor Red
        return $false
    }

    if (-not (Test-Path (Join-Path $frontend 'node_modules'))) {
        Write-Host '  node_modules is missing - running "npm install" first ...' -ForegroundColor Yellow
        $install = Start-Process -FilePath $npm -ArgumentList 'install' -WorkingDirectory $frontend `
            -WindowStyle Hidden -PassThru -Wait `
            -RedirectStandardOutput (Join-Path $logDir 'frontend-install.log') `
            -RedirectStandardError (Join-Path $logDir 'frontend-install.error.log')
        if ($install.ExitCode -ne 0) {
            Write-Host '  [FAILED] npm install failed - inspect logs\frontend-install.log' -ForegroundColor Red
            return $false
        }
    }

    $outLog = Join-Path $logDir 'frontend.log'
    $errLog = Join-Path $logDir 'frontend.error.log'
    Remove-Item $outLog, $errLog -Force -ErrorAction SilentlyContinue

    # Vite otherwise treats the inherited console input as an interactive TTY. When this
    # detached child loses that input, Vite can throw an unhandled stdin EPIPE after printing
    # its "ready" banner and exit before the port check succeeds. CI=true disables those
    # terminal shortcuts and stdin-close handling for this child only.
    $previousCi = $env:CI
    $env:CI = 'true'
    try {
        $process = Start-Process -FilePath $npm -ArgumentList 'run', 'dev' -WorkingDirectory $frontend `
            -WindowStyle Hidden -PassThru -RedirectStandardOutput $outLog -RedirectStandardError $errLog
    } finally {
        if ($null -eq $previousCi) {
            Remove-Item Env:CI -ErrorAction SilentlyContinue
        } else {
            $env:CI = $previousCi
        }
    }

    $Pids['frontend'] = $process.Id

    $deadline = (Get-Date).AddSeconds(150)
    while ((Get-Date) -lt $deadline) {
        $process.Refresh()
        if ($process.HasExited) {
            Write-Host '  [FAILED] the frontend process stopped unexpectedly.' -ForegroundColor Red
            Write-Host '  inspect: logs\frontend.log and logs\frontend.error.log' -ForegroundColor Red
            Show-LogTail 'frontend'
            return $false
        }
        if (Test-FrontendReady) {
            # The frontend URL is already in the startup header - one clean line here.
            Write-Host 'Started Frontend' -ForegroundColor Green
            return $true
        }
        Start-Sleep -Milliseconds 750
    }

    Write-Host ('  [FAILED] the frontend did not open port {0} within 150s.' -f $frontendPort) -ForegroundColor Red
    Write-Host '  inspect: logs\frontend.log and logs\frontend.error.log' -ForegroundColor Red
    Show-LogTail 'frontend'
    return $false
}

# The frontend is a plain dev server: it does not register in Eureka and the backend keeps
# working without it, so a frontend problem is reported with its log file but is not fatal.
$frontendOk = Start-Frontend

# ---------------------------------------------------------------------------
#  Save the PIDs so stop-all.ps1 can shut this project down precisely
# ---------------------------------------------------------------------------
try {
    $pids | ConvertTo-Json | Set-Content -Path $pidFile -Encoding utf8
} catch {
    Write-Warning "could not write $pidFile - stop-all.ps1 will fall back to matching processes by path."
}

# ---------------------------------------------------------------------------
#  Wait until every application has registered itself in Eureka
# ---------------------------------------------------------------------------
# Without this wait an order placed immediately after startup could be charged while
# PAYMENT-SERVICE is not discoverable yet, leaving the order PAYMENT_PENDING.
$registered = @()
if ($failed.Count -eq 0) {
    Write-Host ''
    Write-Host 'Waiting for the five applications and both Restaurant Service instances to register in Eureka...' -ForegroundColor Yellow
    $deadline = (Get-Date).AddSeconds(120)
    $registered = Get-RegisteredApps
    while ((Get-Date) -lt $deadline -and (@($expectedApps | Where-Object { $_ -notin $registered }).Count -gt 0 -or -not (Test-RestaurantInstanceRegistered 8082) -or -not (Test-RestaurantInstanceRegistered 8085))) {
        Start-Sleep -Seconds 3
        $registered = Get-RegisteredApps
    }
}

$missing = @($expectedApps | Where-Object { $_ -notin $registered })
$restaurant8082Registered = Test-RestaurantInstanceRegistered 8082
$restaurant8085Registered = Test-RestaurantInstanceRegistered 8085

Write-Host ''
if ($failed.Count -gt 0) {
    Write-Host ('STARTUP FAILED for: ' + ($failed -join ', ')) -ForegroundColor Red
    Write-Host 'Open the log file(s) below to see the real error:' -ForegroundColor Red
    foreach ($name in $failed) {
        Write-Host ("   logs\{0}.log" -f $name) -ForegroundColor Red
        Write-Host ("   logs\{0}.error.log" -f $name) -ForegroundColor Red
    }
    Write-Host 'Stop whatever did start with:  .\stop-all.ps1' -ForegroundColor Yellow
} elseif ($missing.Count -eq 0 -and $restaurant8082Registered -and $restaurant8085Registered) {
    Write-Host 'All five applications are registered in Eureka; RESTAURANT-SERVICE is UP on ports 8082 and 8085.' -ForegroundColor Green

    # Only claim that the system is ready when the frontend is up as well.
    if ($frontendOk) {
        Write-Host ''
        Write-Host 'System is ready.' -ForegroundColor Green
        Write-Host ''
        Write-Host ('{0,-12} : http://localhost:{1}' -f 'Eureka', (Get-ServicePort 'eureka-server'))
        Write-Host ('{0,-12} : http://localhost:{1}' -f 'API Gateway', (Get-ServicePort 'api-gateway'))
        Write-Host ('{0,-12} : http://localhost:{1}' -f 'Frontend', $frontendPort)
    }
} else {
    Write-Host 'Some applications or instances are not registered yet:' -ForegroundColor Yellow
    Write-Host ('   registered: ' + ($registered -join ', ')) -ForegroundColor Cyan
    Write-Host ('   missing   : ' + ($missing -join ', ')) -ForegroundColor Yellow
    if (-not $restaurant8082Registered) { Write-Host '   missing   : RESTAURANT-SERVICE instance on port 8082' -ForegroundColor Yellow }
    if (-not $restaurant8085Registered) { Write-Host '   missing   : RESTAURANT-SERVICE instance on port 8085' -ForegroundColor Yellow }
    Write-Host '   they may still be starting - check the Eureka dashboard again in a few seconds' -ForegroundColor Yellow
}

# The frontend is not fatal for the backend, so it is only mentioned when it failed.
if (-not $frontendOk) {
    Write-Host 'Frontend: NOT running - see logs\frontend.log' -ForegroundColor Red
}

Write-Host ''
Write-Host 'Stop everything with: .\stop-all.ps1' -ForegroundColor Cyan
Write-Host ''

if ($failed.Count -gt 0) { exit 1 }
