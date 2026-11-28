# ============================================================================
#  DemandBite - build all six Spring Boot services
#  Usage:  powershell -ExecutionPolicy Bypass -File .\build-all.ps1
# ============================================================================

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

# --- locate maven ------------------------------------------------------------
# Preference order:
#   1. the project's own Maven Wrapper (mvnw.cmd) - no global Maven needed at all
#   2. mvn on PATH   3. well-known install folders   4. any extracted apache-maven* folder
$mvn = $null
$wrapper = Join-Path $root 'mvnw.cmd'

if (Test-Path $wrapper) {
    $mvn = $wrapper
    Write-Host "Using the project Maven Wrapper: $mvn" -ForegroundColor Cyan
} else {
    $mvn = (Get-Command mvn -ErrorAction SilentlyContinue).Source
    if (-not $mvn) {
        $candidates = @(
            'D:\apache-maven-3.9.12-bin\apache-maven-3.9.12\bin\mvn.cmd',
            'C:\apache-maven-3.9.12-bin\apache-maven-3.9.12\bin\mvn.cmd',
            'C:\Program Files\apache-maven-3.9.12\bin\mvn.cmd'
        )
        if ($env:MAVEN_HOME) { $candidates = @((Join-Path $env:MAVEN_HOME 'bin\mvn.cmd')) + $candidates }
        $mvn = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1

        if (-not $mvn) {
            # last resort: any extracted apache-maven* folder on the fixed drives / in Program Files
            $mvn = Get-ChildItem -Path 'D:\', 'C:\', 'C:\Program Files' -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -match 'maven' } |
                Get-ChildItem -Filter 'mvn.cmd' -Recurse -Depth 2 -ErrorAction SilentlyContinue |
                Select-Object -First 1 -ExpandProperty FullName
        }
        if ($mvn) {
            Write-Host "Maven is not on PATH - using: $mvn" -ForegroundColor Yellow
            Write-Host 'Tip: add that "bin" folder to PATH to be able to type "mvn" yourself (README section 4).' -ForegroundColor DarkGray
        }
    }
    if (-not $mvn) { throw 'Maven was not found. Install Maven 3.9+ or add it to PATH, then run this script again.' }
    Write-Host "Using Maven: $mvn" -ForegroundColor Cyan
}

& $mvn -B -f (Join-Path $root 'pom.xml') -DskipTests clean package
if ($LASTEXITCODE -ne 0) { throw 'Maven build failed - see the output above.' }

Write-Host "`nAll DemandBite services built successfully." -ForegroundColor Green
