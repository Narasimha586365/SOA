# ============================================================================
#  DemandBite - automatic end-to-end verification of the system
#  (the same steps you perform manually in Postman, executed as HTTP calls)
#
#  Usage:  powershell -ExecutionPolicy Bypass -File .\verify.ps1
#  Requires: all services running (.\start-all.ps1)
#
#  The script first waits until the five applications are registered in Eureka,
#  so the order it places is charged by PAYMENT-SERVICE on the first attempt.
#  It then checks the Eureka registry, the API Gateway root endpoint, the Gateway
#  routes, JWT authentication, restaurants, orders (Feign -> payment) and the
#  React frontend (dev server + production build).
# ============================================================================

$ProgressPreference = 'SilentlyContinue'   # keep the demo output free of progress noise
$base = 'http://localhost:8080'
$passed = 0
$failed = 0

function Report {
    param([string]$Name, [bool]$Ok, [string]$Detail)
    if ($Ok) {
        Write-Host ("  [PASS] {0} - {1}" -f $Name, $Detail) -ForegroundColor Green
        $script:passed++
    } else {
        Write-Host ("  [FAIL] {0} - {1}" -f $Name, $Detail) -ForegroundColor Red
        $script:failed++
    }
}

function Status-Of {
    param([string]$Method, [string]$Url, [string]$Token, $Body, [string]$Accept)
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    if ($Accept) { $headers['Accept'] = $Accept }
    try {
        if ($Body) {
            $response = Invoke-WebRequest -Uri $Url -Method $Method -Headers $headers `
                -ContentType 'application/json' -Body $Body -UseBasicParsing -TimeoutSec 30
        } else {
            $response = Invoke-WebRequest -Uri $Url -Method $Method -Headers $headers -UseBasicParsing -TimeoutSec 30
        }
        return @{ Status = [int]$response.StatusCode; Body = $response.Content }
    } catch {
        $status = 0
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
        $body = ''
        if ($_.ErrorDetails) { $body = $_.ErrorDetails.Message }
        return @{ Status = $status; Body = $body }
    }
}

Write-Host "`n=== DemandBite verification ===" -ForegroundColor Cyan
Write-Host "Gateway: $base`n"

# ------------------------------------------------- 0. API Gateway root endpoint
$gatewayRoot = Status-Of -Method 'GET' -Url "$base/" -Token $null
$gatewayRootOk = $gatewayRoot.Status -eq 200 -and $gatewayRoot.Body -match 'DemandBite API Gateway'
Report 'GET / (API Gateway root endpoint)' $gatewayRootOk `
    "expected 200 with the DemandBite gateway banner, got $($gatewayRoot.Status)"

# ---------------------------------------------------------------- 0. Eureka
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

$expectedApps = @('API-GATEWAY', 'AUTH-SERVICE', 'RESTAURANT-SERVICE', 'ORDER-SERVICE', 'PAYMENT-SERVICE')

# Wait (max 90 s) until every service has registered itself: right after a restart the order
# would otherwise be placed before PAYMENT-SERVICE is discoverable through Eureka.
$deadline = (Get-Date).AddSeconds(90)
$appNames = Get-RegisteredApps
while ((Get-Date) -lt $deadline -and @($expectedApps | Where-Object { $_ -notin $appNames }).Count -gt 0) {
    Start-Sleep -Seconds 3
    $appNames = Get-RegisteredApps
}
$missingApps = @($expectedApps | Where-Object { $_ -notin $appNames })
$registryDetail = "registered applications: " + ($appNames -join ', ')
if ($missingApps.Count -gt 0) { $registryDetail += " | missing: " + ($missingApps -join ', ') }
Report 'Eureka registry (all five applications)' ($missingApps.Count -eq 0) $registryDetail

# ---------------------------------------------------------------- 1. register
$stamp = Get-Date -Format 'HHmmssfff'
$email = "review1.$stamp@gmail.com"
$registerBody = @{ name = 'Narasimha'; email = $email; password = 'Password@123' } | ConvertTo-Json
$register = Status-Of -Method 'POST' -Url "$base/api/auth/register" -Token $null -Body $registerBody
Report 'POST /api/auth/register' ($register.Status -eq 201) "expected 201, got $($register.Status)"

# ------------------------------------------------- invalid email validation
$badBody = @{ name = 'Narasimha'; email = 'student@gmail'; password = 'Password@123' } | ConvertTo-Json
$bad = Status-Of -Method 'POST' -Url "$base/api/auth/register" -Token $null -Body $badBody
Report 'Invalid email rejected' ($bad.Status -eq 400) "expected 400, got $($bad.Status)"

# ---------------------------------------------------------------- 2. login
$loginBody = @{ email = $email; password = 'Password@123' } | ConvertTo-Json
$login = Status-Of -Method 'POST' -Url "$base/api/auth/login" -Token $null -Body $loginBody
$token = $null
if ($login.Status -eq 200) { $token = ($login.Body | ConvertFrom-Json).token }
$tokenLooksValid = $token -and $token.StartsWith('eyJ') -and ($token -split '\.').Count -eq 3
$tokenPreview = ''
if ($token) { $tokenPreview = $token.Substring(0, [Math]::Min(40, $token.Length)) + '...' }
Report 'POST /api/auth/login returns a JWT' $tokenLooksValid ("token: $tokenPreview")

# ------------------------------------------------- 3. protected without token
$unauthorized = Status-Of -Method 'GET' -Url "$base/api/restaurants" -Token $null
Report 'GET /api/restaurants WITHOUT JWT' ($unauthorized.Status -eq 401) "expected 401, got $($unauthorized.Status)"

# ------------------------------------------------- 4. protected with token
$authorized = Status-Of -Method 'GET' -Url "$base/api/restaurants" -Token $token
$restaurantName = ''
if ($authorized.Status -eq 200) {
    $restaurants = $authorized.Body | ConvertFrom-Json
    $restaurantName = $restaurants[0].name
}
Report 'GET /api/restaurants WITH JWT' ($authorized.Status -eq 200) `
    "expected 200, got $($authorized.Status) (first restaurant: $restaurantName)"

# ------------------------------------------------- 5. menu + profile
$menu = Status-Of -Method 'GET' -Url "$base/api/restaurants/1/menu" -Token $token
Report 'GET /api/restaurants/1/menu' ($menu.Status -eq 200) "expected 200, got $($menu.Status)"

$me = Status-Of -Method 'GET' -Url "$base/api/auth/me" -Token $token
Report 'GET /api/auth/me (JWT identity)' ($me.Status -eq 200) "expected 200, got $($me.Status)"

# ------------------------------------------------- 6. place an order (order -> payment)
$orderBody = @{
    restaurantId    = 1
    deliveryAddress = 'Flat 402, Aparna Cyber Life, Nallagandla, Hyderabad'
    paymentMethod   = 'CARD'
    items           = @(
        @{ menuItemId = 1; name = 'Hyderabadi Chicken Dum Biryani'; price = 320; quantity = 1 }
        @{ menuItemId = 6; name = 'Mirchi Ka Salan'; price = 90; quantity = 1 }
    )
} | ConvertTo-Json -Depth 5

$order = Status-Of -Method 'POST' -Url "$base/api/orders" -Token $token -Body $orderBody
$orderJson = $null
if ($order.Status -eq 201) { $orderJson = $order.Body | ConvertFrom-Json }

# If PAYMENT-SERVICE was not reachable the order is stored as PAYMENT_PENDING. The documented
# recovery path is POST /api/orders/{code}/pay - use it once so the check below is deterministic.
if ($orderJson -and $orderJson.status -eq 'PAYMENT_PENDING') {
    Write-Host '  (order stored as PAYMENT_PENDING - retrying via POST /api/orders/{code}/pay)' -ForegroundColor Yellow
    $retry = Status-Of -Method 'POST' -Url "$base/api/orders/$($orderJson.orderCode)/pay" -Token $token
    if ($retry.Status -eq 200) { $orderJson = $retry.Body | ConvertFrom-Json }
}

$orderOk = ($order.Status -eq 201) -and $orderJson -and ($orderJson.status -eq 'PAID')
$orderDetail = "expected 201 with status PAID, got $($order.Status) / $($orderJson.status)"
if ($orderJson) {
    $orderDetail = "order $($orderJson.orderCode) | status $($orderJson.status) | " +
        "paymentId $($orderJson.paymentId) | total $($orderJson.totalAmount)"
}
Report 'POST /api/orders (order -> payment via Eureka)' $orderOk $orderDetail

# ------------------------------------------------- 7. payment lookup
if ($orderJson -and $orderJson.paymentId) {
    $payment = Status-Of -Method 'GET' -Url "$base/api/payments/$($orderJson.paymentId)" -Token $token
    Report 'GET /api/payments/{paymentId}' ($payment.Status -eq 200) "expected 200, got $($payment.Status)"
} else {
    Report 'GET /api/payments/{paymentId}' $false 'no paymentId - the payment service was unreachable'
}

# ------------------------------------------------- 8. order history of the user
if ($me.Status -eq 200) {
    $userId = ($me.Body | ConvertFrom-Json).id
    $history = Status-Of -Method 'GET' -Url "$base/api/orders/user/$userId" -Token $token
    Report 'GET /api/orders/user/{userId}' ($history.Status -eq 200) "expected 200, got $($history.Status)"
}

# ---------------------------------------------------------------- frontend
$frontendRoot = Join-Path $PSScriptRoot 'FRONTEND'
$frontendUrl  = 'http://localhost:5173/'

$pageOk = $false
$brandOk = $false
try {
    $page = (Invoke-WebRequest -Uri $frontendUrl -UseBasicParsing -TimeoutSec 15).Content
    $pageOk = $true
    $brandOk = $page -match 'DemandBite'
} catch {
    $pageOk = $false
}
Report 'Frontend dev server (http://localhost:5173)' $pageOk `
    'expected the Vite dev server to serve the React index page'
Report 'Frontend branding shows DemandBite' $brandOk `
    'expected the served HTML to contain the DemandBite title/description'

$npm = (Get-Command npm.cmd -ErrorAction SilentlyContinue).Source
if (-not $npm) { $npm = (Get-Command npm -ErrorAction SilentlyContinue).Source }

if (-not $npm) {
    Report 'Frontend production build (npm run build)' $false 'npm was not found on this machine'
} else {
    Write-Host '  building the frontend (npm run build) - this takes a few seconds ...' -ForegroundColor DarkGray
    $buildLog = Join-Path $env:TEMP 'demandbite-frontend-build.log'
    Push-Location $frontendRoot
    & $npm run build *> $buildLog
    $buildExit = $LASTEXITCODE
    Pop-Location
    # `dist` is generated build output - remove it again so the project folder stays clean.
    if (Test-Path (Join-Path $frontendRoot 'dist')) {
        Remove-Item (Join-Path $frontendRoot 'dist') -Recurse -Force -ErrorAction SilentlyContinue
    }
    $buildDetail = if ($buildExit -eq 0) { 'vite build completed successfully' } else { "vite build failed - see $buildLog" }
    Report 'Frontend production build (npm run build)' ($buildExit -eq 0) $buildDetail
}

# ---------------------------------------------------------------- summary
Write-Host "`n=== Result: $passed passed, $failed failed ===`n" -ForegroundColor Cyan
if ($failed -gt 0) { exit 1 }
