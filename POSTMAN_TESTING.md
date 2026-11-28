# DemandBite - Postman Testing Guide (Review 1)

Everything in this guide runs against **http://localhost:8080** (the API Gateway).
The microservices themselves are never called directly from Postman, except in the optional
"direct service access" section at the end.

---

## 1. Before you start

| # | Action | Command / URL |
|---|--------|---------------|
| 1 | Build everything (first time only) | `powershell -ExecutionPolicy Bypass -File .\build-all.ps1` |
| 2 | Start Eureka + all services | `powershell -ExecutionPolicy Bypass -File .\start-all.ps1` |
| 3 | Wait for the script to report the five registrations, then open the Eureka dashboard | http://localhost:8761 |
| 4 | Check the gateway | http://localhost:8080/actuator/health |

The Eureka dashboard must list **five** applications:

```
API-GATEWAY   AUTH-SERVICE   RESTAURANT-SERVICE   ORDER-SERVICE   PAYMENT-SERVICE
```

> `MyOwn` can also appear in the raw JSON feed - it comes from
> `"dataCenterInfo":{"@class":"com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo","name":"MyOwn"}`,
> the data-centre name of the instance, and is **not** a service. Ignore it. When parsing the feed
> yourself, match case-sensitively (`Select-String -CaseSensitive`): PowerShell's default matching is
> case-insensitive and would otherwise report `MyOwn` as an application.

---

## 2. Import the Postman collection

1. Postman -> **Import** -> **File** -> choose `D:\SOA\postman_collection.json`.
2. Open the collection **DemandBite (PS014) - Review 1** (24 requests in 5 folders).
3. Check the **Variables** tab of the collection:

| Variable | Default value | Filled automatically? |
|----------|---------------|------------------------|
| `baseUrl` | `http://localhost:8080` | no (already correct) |
| `token` | *(empty)* | **yes** - by the "1. Auth / 2. Login" test script |
| `userId` | *(empty)* | yes - from register / login |
| `restaurantId` | `1` | yes - from the restaurant list |
| `orderId`, `paymentId` | `ORD-10001`, `PAY-10001` | yes - from placing an order |

**Fastest demo path:** run `1. Auth / 2. Login` first. Its test script stores the JWT in the
`{{token}}` collection variable, so every protected request is ready to run.

---

## 3. Test 1 - Register a new user

**Request**

```http
POST http://localhost:8080/api/auth/register
Content-Type: application/json
```

```json
{
  "name": "Narasimha",
  "email": "student@gmail.com",
  "password": "Password@123"
}
```

**Expected: `201 Created`**

```json
{
  "id": 3,
  "name": "Narasimha",
  "email": "student@gmail.com",
  "role": "USER",
  "enabled": true,
  "createdAt": "2026-09-27T18:04:11.512Z"
}
```

The password is **never** returned and is stored as a BCrypt hash in the H2 database
(`auth-service/data/quickbite-auth.mv.db`).

Runs through: **Postman -> API Gateway :8080 -> AUTH-SERVICE :8081 -> H2 database**

---

## 4. Test 2 - Login and SEE THE JWT (the key Review 1 step)

**Request**

```http
POST http://localhost:8080/api/auth/login
Content-Type: application/json
```

```json
{
  "email": "student@gmail.com",
  "password": "Password@123"
}
```

**Expected: `200 OK` - the token is visible in the response body**

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJzdHVkZW50QGdtYWlsLmNvbSIsInVpZCI6MywibmFtZSI6Ik5hcmFzaW1oYSIsInJvbGUiOiJVU0VSIiwiaXNzIjoicXVpY2tiaXRlLWF1dGgtc2VydmljZSIsImlhdCI6MTc1OTAwMDY1MSwiZXhwIjoxNzU5MDg3MDUxfQ.4t0mYw9k3sZ0Q0p7Yk9tXyP6O0u8dQ1rW5n8mK2fQ4o",
  "tokenType": "Bearer",
  "username": "student@gmail.com",
  "userId": 3,
  "name": "Narasimha",
  "email": "student@gmail.com",
  "role": "USER",
  "issuedAt": "2026-09-27T18:04:11.512Z",
  "expiresAt": "2026-09-28T18:04:11.512Z"
}
```

Points to mention while presenting:

* `token` is a real HMAC-SHA256 signed JWT - three Base64-URL parts separated by dots.
* `tokenType` is `Bearer`, so Postman can use it directly as a Bearer token.
* `expiresAt` = issued time + 24 hours (development expiry).
* Paste the token into https://jwt.io to show the claims: `sub`, `uid`, `name`, `role`, `iss`, `iat`, `exp`.

**Copy the token** with the Postman "Copy" button - you paste it in Test 4.

---

## 5. Test 3 - Protected API WITHOUT a token -> 401 Unauthorized

**Request**

```http
GET http://localhost:8080/api/restaurants
```

(no Authorization header at all)

**Expected: `401 Unauthorized`**

```json
{
  "timestamp": "2026-09-27T18:05:02.184+05:30",
  "status": 401,
  "error": "Unauthorized",
  "message": "Access denied: a valid JWT is required. Send header 'Authorization: Bearer <token>'.",
  "path": "/api/restaurants"
}
```

The request is stopped **at the API Gateway** (`JwtAuthenticationFilter`), so it never reaches
the restaurant service. The gateway log shows:

```
401 Unauthorized -> GET /api/restaurants (no bearer token supplied)
```

---

## 6. Test 4 - Protected API WITH the JWT -> 200 OK

**Request**

```http
GET http://localhost:8080/api/restaurants
Authorization: Bearer <PASTE-THE-JWT-FROM-TEST-2>
Accept: application/json
```

In Postman: **Authorization** tab -> Type **Bearer Token** -> paste the token into the *Token* field.

**Expected: `200 OK`** with the four sample restaurants:

```json
[
  {
    "id": 1,
    "name": "DemandBite Biryani House",
    "tagline": "Slow-cooked dum biryani, Hyderabad style",
    "cuisine": "Biryani, Hyderabadi",
    "city": "Hyderabad",
    "rating": 4.5,
    "deliveryTimeMinutes": 35,
    "priceForTwo": 450,
    "menuItemCount": 6
  },
  {
    "id": 2,
    "name": "Pizza Corner",
    "cuisine": "Pizza, Italian",
    "city": "Bengaluru",
    "rating": 4.3,
    "deliveryTimeMinutes": 30,
    "priceForTwo": 600,
    "menuItemCount": 6
  },
  {
    "id": 3,
    "name": "South Indian Kitchen",
    "cuisine": "South Indian, Breakfast",
    "city": "Chennai",
    "rating": 4.6,
    "deliveryTimeMinutes": 25,
    "priceForTwo": 300,
    "menuItemCount": 6
  },
  {
    "id": 4,
    "name": "Burger Junction",
    "cuisine": "Burgers, American",
    "city": "Hyderabad",
    "rating": 4.2,
    "deliveryTimeMinutes": 28,
    "priceForTwo": 400,
    "menuItemCount": 5
  }
]
```

Also worth showing:

| Request | Expected |
|---------|----------|
| `GET /api/restaurants/1` | 200 with the restaurant plus the full menu |
| `GET /api/restaurants/1/menu` | 200 with the menu items |
| `GET /api/restaurants?search=pizza` | 200 with only Pizza Corner |
| `GET /api/auth/me` | 200 with **your** profile (identity read from the JWT) |
| `GET /api/restaurants/999` | 404 Not Found with a JSON error body |

---

## 7. Test 5 - Validation checks (email and password rules)

| Scenario | Request body | Expected |
|----------|--------------|----------|
| Invalid email | `{"name":"Narasimha","email":"student@gmail","password":"Password@123"}` | **400**, `fieldErrors.email` = "Email must be in the format name@domain.com ..." |
| Email without @ | `"email": "student"` | **400** |
| Missing domain | `"email": "@gmail.com"` | **400** |
| Short password | `"password": "123"` | **400** ("Password must be between 8 and 64 characters") |
| Duplicate email | register `student@gmail.com` a second time | **409 Conflict** ("Email is already registered") |
| Wrong password | login with `Password@124` | **401** ("Invalid email or password") |

---

## 8. Test 6 - Order -> Payment inter-service flow

**Request**

```http
POST http://localhost:8080/api/orders
Authorization: Bearer <JWT>
Content-Type: application/json
```

```json
{
  "restaurantId": 1,
  "deliveryAddress": "Flat 402, Aparna Cyber Life, Nallagandla, Hyderabad",
  "paymentMethod": "CARD",
  "items": [
    { "menuItemId": 1, "name": "Hyderabadi Chicken Dum Biryani", "price": 320, "quantity": 1 },
    { "menuItemId": 6, "name": "Mirchi Ka Salan", "price": 90, "quantity": 1 }
  ]
}
```

**Expected: `201 Created`**

```json
{
  "id": 1,
  "orderCode": "ORD-10001",
  "userId": 3,
  "customerName": "Narasimha",
  "restaurantId": 1,
  "restaurantName": "DemandBite Biryani House",
  "deliveryAddress": "Flat 402, Aparna Cyber Life, Nallagandla, Hyderabad",
  "items": [
    { "menuItemId": 1, "name": "Hyderabadi Chicken Dum Biryani", "price": 320, "quantity": 1, "lineTotal": 320 },
    { "menuItemId": 6, "name": "Mirchi Ka Salan", "price": 90, "quantity": 1, "lineTotal": 90 }
  ],
  "totalAmount": 410,
  "status": "PAID",
  "paymentMethod": "CARD",
  "paymentId": "PAY-10001",
  "createdAt": "2026-09-27T18:06:10.221Z",
  "updatedAt": "2026-09-27T18:06:10.902Z"
}
```

What happened inside the backend:

```
ORDER-SERVICE   : saved the order (PENDING)
                : resolved "RESTAURANT-SERVICE" in Eureka -> restaurantName filled in automatically
                : resolved "PAYMENT-SERVICE"    in Eureka -> POST /api/payments { "amount": 410 }
PAYMENT-SERVICE : mock processor returned SUCCESS (PAY-10001)
ORDER-SERVICE   : status updated to PAID, paymentId stored, response returned
```

Follow-up requests:

| Request | Expected |
|---------|----------|
| `GET /api/orders/ORD-10001` | 200 - the paid order |
| `GET /api/orders/user/{{userId}}` | 200 - order history of the logged-in customer |
| `GET /api/payments/PAY-10001` | 200 - `{"paymentId":"PAY-10001","orderId":"ORD-10001","amount":410,"status":"SUCCESS", ...}` |
| `GET /api/payments/order/ORD-10001` | 200 - all payment attempts of that order |
| `PUT /api/orders/ORD-10001/status` with `{"status":"ACCEPTED"}` | 200 - restaurant accepted the order |
| `PUT /api/orders/ORD-10001/status` with `{"status":"CONFIRMED"}` | 200 - order confirmed |
| `PUT /api/orders/ORD-10001/status` with `{"status":"PENDING"}` | **409 Conflict** (status transition not allowed) |

### Demonstrating a failed payment (optional, very effective)

1. `POST /api/payments` with `"simulateFailure": true` -> response `"status": "FAILED"`.
2. Stop the payment service (`.\stop-all.ps1` then start only the other five services) and place an
   order -> the order is still created but its status becomes **PAYMENT_PENDING**
   (graceful degradation, no data loss).
3. Start the payment service again and call `POST /api/orders/{code}/pay` -> the order becomes **PAID**.

### Cash on delivery

`"paymentMethod": "COD"` skips the payment service completely and confirms the order immediately
(status **CONFIRMED**, no `paymentId`).

---

## 9. cURL equivalents (if Postman is unavailable)

```powershell
# 1. Register
curl.exe -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d "{\"name\":\"Narasimha\",\"email\":\"student@gmail.com\",\"password\":\"Password@123\"}"

# 2. Login (copy the token from the response)
curl.exe -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{\"email\":\"student@gmail.com\",\"password\":\"Password@123\"}"

# 3. Protected call WITH the token
curl.exe http://localhost:8080/api/restaurants -H "Authorization: Bearer <TOKEN>"

# 4. Protected call WITHOUT the token -> 401
curl.exe -i http://localhost:8080/api/restaurants
```

---

## 10. Automated alternative

`verify.ps1` performs exactly the steps of this guide with HTTP calls and prints
`[PASS]` / `[FAIL]` for each check:

```powershell
powershell -ExecutionPolicy Bypass -File .\verify.ps1
```

Verified output on this machine:

```
  [PASS] GET / (API Gateway root endpoint) - expected 200 with the DemandBite gateway banner, got 200
  [PASS] Eureka registry (all five applications) - registered applications: API-GATEWAY, AUTH-SERVICE, ORDER-SERVICE, PAYMENT-SERVICE, RESTAURANT-SERVICE
  [PASS] POST /api/auth/register - expected 201, got 201
  [PASS] Invalid email rejected - expected 400, got 400
  [PASS] POST /api/auth/login returns a JWT - token: eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJyZXZpZXc...
  [PASS] GET /api/restaurants WITHOUT JWT - expected 401, got 401
  [PASS] GET /api/restaurants WITH JWT - expected 200, got 200 (first restaurant: DemandBite Biryani House)
  [PASS] GET /api/restaurants/1/menu - expected 200, got 200
  [PASS] GET /api/auth/me (JWT identity) - expected 200, got 200
  [PASS] POST /api/orders (order -> payment via Eureka) - order ORD-10001 | status PAID | paymentId PAY-10001 | total 410
  [PASS] GET /api/payments/{paymentId} - expected 200, got 200
  [PASS] GET /api/orders/user/{userId} - expected 200, got 200
  [PASS] Frontend dev server (http://localhost:5173) - expected the Vite dev server to serve the React index page
  [PASS] Frontend branding shows DemandBite - expected the served HTML to contain the DemandBite title/description
  [PASS] Frontend production build (npm run build) - vite build completed successfully

=== Result: 15 passed, 0 failed ===
```

The script waits for the five registrations before it starts, so the order is charged by
`PAYMENT-SERVICE` on the first attempt. It also checks the API Gateway root endpoint and the React
frontend (dev server + production build).

---

## 11. Troubleshooting

| Symptom | Cause / fix |
|---------|-------------|
| `503 Service Unavailable` | The gateway cannot find the target service in Eureka. `start-all.ps1` waits until all five applications are registered before it exits, so this normally only happens if you started the services manually. |
| `401` with a token you just copied | The copy is incomplete or the token expired (24 h). Login again. |
| `500` on `/api/auth/login` | Old database schema. Stop everything, delete the `auth-service/data` folder and restart. |
| Port already in use (8080/8081/...) | Run `.\stop-all.ps1` first, then `.\start-all.ps1`. |
| `Something went wrong` in Postman with no status | The gateway is not running - check `logs\api-gateway.log`. |
| 409 "Email is already registered" | Use another email (`student1@gmail.com`) or delete the `auth-service/data` folder to reset the demo database. |
| Orders remain `PAYMENT_PENDING` | `PAYMENT-SERVICE` was not reachable or not registered when the order was placed (`start-all.ps1` waits for all five registrations, so this normally means the service is down). Start it and call `POST /api/orders/{code}/pay` - the status becomes `PAID`. |
| `mvn` is not recognized | Maven is not on that terminal's `PATH`. You do not need it: the project Maven Wrapper (`.\mvnw.cmd`) and `.\build-all.ps1` resolve Maven themselves, and `.\start-all.ps1` runs the packaged jars. To type `mvn` directly, open a new terminal (its `bin` folder is on the user `PATH` now) or reload VS Code once. |

Service log files (created by `start-all.ps1`):

```
logs\eureka-server.log     logs\auth-service.log      logs\restaurant-service.log
logs\order-service.log     logs\payment-service.log   logs\api-gateway.log
logs\frontend.log
```

Every process writes its own log file - there are no separate transcript files.

---

## 12. Optional - calling a service directly (shows "defence in depth")

Each service validates the JWT itself, so security does not depend only on the gateway:

| Direct call | Result |
|-------------|--------|
| `GET http://localhost:8081/api/auth/me` (no token) | **401** |
| `GET http://localhost:8082/api/restaurants` (no token) | **401** |
| `GET http://localhost:8082/api/restaurants` (with token) | **200** |
| `GET http://localhost:8083/api/orders/ORD-10001` (no token) | **401** |
| `GET http://localhost:8084/api/payments/PAY-10001` (no token) | **401** |
| `GET http://localhost:8081/api/auth/health` | **200** (public) |

This is useful if a faculty member asks: *"What if someone bypasses the gateway?"*



