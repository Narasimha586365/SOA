# ============================================================================
#  DemandBite - stop every process started by start-all.ps1
#  Usage:  powershell -ExecutionPolicy Bypass -File .\stop-all.ps1
#
#  Stops ONLY processes that belong to this project:
#    * the Spring Boot jars running from  <root>\<service>\target, including
#      both Restaurant Service instances (ports 8082 and 8085)
#    * the loopback-only Restaurant H2 TCP server, after both Restaurant instances
#    * the React / Vite dev server started from <root>\FRONTEND
#  Unrelated Java / Node processes on the computer are never touched.
# ============================================================================

$ErrorActionPreference = 'SilentlyContinue'
$root    = $PSScriptRoot
$pidFile = Join-Path $root 'logs\service-pids.json'
$h2TcpPort = 9123
$h2ServerJar = Join-Path $root 'restaurant-service\target\h2-server\h2-server.jar'

$backendPattern  = [regex]::Escape($root) + '\\(eureka-server|api-gateway|auth-service|restaurant-service|order-service|payment-service)\\target'
$frontendPattern = [regex]::Escape($root) + '\\FRONTEND'

function Get-ChildProcessIds {
    param([int]$ParentId)
    foreach ($child in @(Get-CimInstance Win32_Process -Filter "ParentProcessId = $ParentId" -ErrorAction SilentlyContinue)) {
        $child.ProcessId
        Get-ChildProcessIds -ParentId $child.ProcessId
    }
}

function Get-ProjectProcessKind {
    # A process belongs to this project when its own command line - or the command line of one
    # of its children - points at this project folder. Returns '', 'backend' or 'frontend'.
    param($Process)
    if ($Process.CommandLine -and $Process.CommandLine -match $frontendPattern) { return 'frontend' }
    if ($Process.CommandLine -and $Process.CommandLine -match $backendPattern)  { return 'backend' }
    foreach ($childId in @(Get-ChildProcessIds -ParentId $Process.ProcessId)) {
        $child = Get-CimInstance Win32_Process -Filter "ProcessId = $childId" -ErrorAction SilentlyContinue
        if ($child -and $child.CommandLine) {
            if ($child.CommandLine -match $frontendPattern) { return 'frontend' }
            if ($child.CommandLine -match $backendPattern)  { return 'backend' }
        }
    }
    return ''
}

function Get-ProjectProcessLabel {
    param($Process)
    $commandLine = [string]$Process.CommandLine
    if ($commandLine -match 'org\.h2\.tools\.Server') { return 'restaurant-h2-tcp' }
    if ($commandLine -match 'restaurant-service-1\.0\.0\.jar') {
        if ($commandLine -match '--server\.port=8085') { return 'restaurant-service-8085' }
        return 'restaurant-service'
    }
    if ($Process.CommandLine -and $Process.CommandLine -match $frontendPattern) { return 'frontend' }
    return [string]$Process.Name
}

function Get-StopPriority {
    param([string]$Name)
    if ($Name -in @('restaurant-service', 'restaurant-service-8085')) { return 0 }
    if ($Name -eq 'restaurant-h2-tcp') { return 2 }
    return 1
}

function Stop-ProcessTree {
    param([int]$RootId, [string]$Label)
    foreach ($childId in @(Get-ChildProcessIds -ParentId $RootId)) {
        Stop-Process -Id $childId -Force -ErrorAction SilentlyContinue
    }
    Stop-Process -Id $RootId -Force -ErrorAction SilentlyContinue

    # A JVM with Spring shutdown hooks needs a moment to disappear - give it up to 8 seconds
    # before reporting a failure, otherwise healthy shutdowns look like errors.
    $deadline = (Get-Date).AddSeconds(8)
    while ((Get-Date) -lt $deadline -and (Get-Process -Id $RootId -ErrorAction SilentlyContinue)) {
        Start-Sleep -Milliseconds 250
    }

    if (Get-Process -Id $RootId -ErrorAction SilentlyContinue) {
        Write-Warning ("could not stop {0} (PID {1}) - close it manually if needed." -f $Label, $RootId)
        return $false
    }
    Write-Host ("  stopped {0,-24} (PID {1})" -f $Label, $RootId) -ForegroundColor Green
    return $true
}

function Stop-H2TcpServer {
    param([int]$RootId, [string]$Label)
    if (-not (Get-Process -Id $RootId -ErrorAction SilentlyContinue)) { return $true }

    if ((Test-Path -LiteralPath $h2ServerJar) -and (Get-Command java -ErrorAction SilentlyContinue)) {
        $java = (Get-Command java -ErrorAction SilentlyContinue).Source
        & $java -cp $h2ServerJar org.h2.tools.Server -tcpShutdown "tcp://127.0.0.1:$h2TcpPort" *> $null
        $deadline = (Get-Date).AddSeconds(8)
        while ((Get-Date) -lt $deadline -and (Get-Process -Id $RootId -ErrorAction SilentlyContinue)) {
            Start-Sleep -Milliseconds 250
        }
        if (-not (Get-Process -Id $RootId -ErrorAction SilentlyContinue)) {
            Write-Host ("  stopped {0,-24} (PID {1}) gracefully" -f $Label, $RootId) -ForegroundColor Green
            return $true
        }
    }

    Write-Warning 'Graceful H2 TCP shutdown did not complete; force-stopping only the tracked H2 server process.'
    return (Stop-ProcessTree -RootId $RootId -Label $Label)
}

function Test-HasTrackedAncestor {
    # True when a parent process is already scheduled for shutdown, so killing this process
    # again would only produce duplicate "stopped" lines.
    param([int]$ProcessId, $Tracked)
    $parentId = (Get-CimInstance Win32_Process -Filter "ProcessId = $ProcessId" -ErrorAction SilentlyContinue).ParentProcessId
    for ($level = 0; $level -lt 20 -and $parentId; $level++) {
        if ($Tracked.ContainsKey([int]$parentId)) { return $true }
        $parentId = (Get-CimInstance Win32_Process -Filter "ProcessId = $parentId" -ErrorAction SilentlyContinue).ParentProcessId
    }
    return $false
}

# ---------------------------------------------------------------- 1. find them
# A. the PIDs recorded by start-all.ps1 (fastest path, still re-validated)
# PIDs are normalised to [int]: Win32_Process reports ProcessId as UInt32 while the JSON file
# gives Int32, and a Hashtable treats those as different keys.
$roots = @{}
if (Test-Path $pidFile) {
    try {
        $recorded = Get-Content $pidFile -Raw | ConvertFrom-Json
        foreach ($entry in $recorded.PSObject.Properties) {
            $recordedId = [int]$entry.Value
            if (Get-Process -Id $recordedId -ErrorAction SilentlyContinue) {
                $roots[$recordedId] = [string]$entry.Name
            }
        }
    } catch {
        Write-Warning 'logs\service-pids.json could not be read - falling back to a path scan.'
    }
}

# B. fall back to scanning for processes whose command line points at this project
$scripts = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -match '^(java|node|cmd|npm)\.exe$' -and $_.CommandLine }

foreach ($candidate in $scripts) {
    $candidateId = [int]$candidate.ProcessId
    if ($roots.ContainsKey($candidateId)) { continue }
    $kind = Get-ProjectProcessKind $candidate
    if (-not $kind) { continue }
    if (Test-HasTrackedAncestor -ProcessId $candidateId -Tracked $roots) { continue }
    $roots[$candidateId] = Get-ProjectProcessLabel $candidate
}

if ($roots.Count -eq 0) {
    Write-Host 'No running DemandBite process was found.' -ForegroundColor Yellow
    if (Test-Path $pidFile) { Remove-Item $pidFile -Force }
    exit 0
}

# ---------------------------------------------------------------- 2. stop them
Write-Host ''
Write-Host 'Stopping the DemandBite system ...' -ForegroundColor Yellow
$stopFailures = @()
$orderedRoots = foreach ($processId in $roots.Keys) {
    $label = [string]$roots[$processId]
    [pscustomobject]@{
        ProcessId = [int]$processId
        Label = $label
        Priority = Get-StopPriority $label
    }
}
foreach ($entry in ($orderedRoots | Sort-Object Priority, ProcessId)) {
    if ($entry.Label -eq 'restaurant-h2-tcp') {
        if (@($stopFailures | Where-Object { $_ -in @('restaurant-service', 'restaurant-service-8085') }).Count -gt 0) {
            Write-Warning 'Leaving the H2 TCP server running because a Restaurant Service instance did not stop.'
            $stopFailures += 'restaurant-h2-tcp (left running while a Restaurant Service remains)'
            continue
        }
        if (-not (Stop-H2TcpServer -RootId $entry.ProcessId -Label $entry.Label)) { $stopFailures += $entry.Label }
    } else {
        if (-not (Stop-ProcessTree -RootId $entry.ProcessId -Label $entry.Label)) { $stopFailures += $entry.Label }
    }
}

if ($stopFailures.Count -gt 0) {
    Write-Warning ('Could not stop all tracked processes; keeping logs\service-pids.json for retry. Failed or deferred: ' + ($stopFailures -join ', '))
    exit 1
}

if (Test-Path $pidFile) { Remove-Item $pidFile -Force }

Write-Host ''
Write-Host 'All DemandBite processes stopped.' -ForegroundColor Cyan

