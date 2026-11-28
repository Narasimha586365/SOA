# DemandBite Review 2: CRUD, JWT, and Load Balancing

This guide uses the existing DemandBite services running in **PostgreSQL mode** (default). Both Restaurant Service instances (8082 and 8085) connect to the same `quickbite_restaurant` PostgreSQL database, so CRUD operations and reads are consistent across both instances.

## 1. Start the services

From a PowerShell window at the project root:

```powershell
Set-Location 'D:\SOA'
powershell -ExecutionPolicy Bypass -File .\start-all.ps1 -DatabaseMode Postgres
```

This starts Eureka, Auth, Restaurant (8082 + 8085), Order, Payment, API Gateway, and the React frontend. Both restaurant instances share the same PostgreSQL database — writes on either instance are immediately visible on the other.

## 2. Confirm Eureka and gateway discovery

```http
GET http://localhost:8761/eureka/apps
Accept: application/json
```

Expected: `RESTAURANT-SERVICE` entry with two instances `UP` at ports 8082 and 8085. The gateway route `lb://RESTAURANT-SERVICE` load-balances across both.

## 3. Obtain a JWT

```http
POST http://localhost:8080/api/auth/login
Content-Type: application/json

{"email": "demo@demandbite.com", "password": "Demo@123"}
```

Expected: **200 OK** with a `token` field. Use `Authorization: Bearer {{token}}` for all protected requests.

| Request | Expected |
|---|---:|
| `GET /api/restaurants` — no token | 401 Unauthorized |
| `GET /api/restaurants` — invalid token | 401 Unauthorized |
| `GET /api/restaurants` — valid token | 200 OK |

## 4. Menu-item CRUD (through the gateway)

All CRUD requests go through the gateway (`http://localhost:8080`). Because both instances share PostgreSQL, writes are visible regardless of which instance handles the request.

### Create

```http
POST http://localhost:8080/api/restaurants/1/menu
Authorization: Bearer {{token}}
Content-Type: application/json

{"name": "Review 2 Test Item", "description": "Temporary CRUD test", "category": "STARTER", "price": 275.00, "vegetarian": false, "available": true}
```

Expected: **201 Created**. Save the returned `id` as `menuItemId`.

### Read

```http
GET http://localhost:8080/api/restaurants/1/menu
Authorization: Bearer {{token}}
```

Expected: **200 OK** — array contains the new item.

### Update

```http
PUT http://localhost:8080/api/restaurants/1/menu/{{menuItemId}}
Authorization: Bearer {{token}}
Content-Type: application/json

{"name": "Review 2 Test Item Updated", "description": "Updated", "category": "STARTER", "price": 299.00, "vegetarian": false, "available": true}
```

Expected: **200 OK** with updated name and price.

### Delete

```http
DELETE http://localhost:8080/api/restaurants/1/menu/{{menuItemId}}
Authorization: Bearer {{token}}
```

Expected: **204 No Content**. Subsequent GET confirms item is absent.

## 5. Load balancing demonstration

Because both instances share PostgreSQL, any write through the gateway is visible on both. To demonstrate load balancing:

1. Create a menu item through the gateway (POST as above).
2. Send `GET http://localhost:8080/api/restaurants/1/menu` 10–12 times.
3. Check the `X-Instance-Id` response header or the Eureka dashboard — requests are distributed across 8082 and 8085.
4. Both instances return the same data (shared PostgreSQL).
5. Delete the test item when done.

## 6. Verification results

```
powershell -ExecutionPolicy Bypass -File .\verify.ps1
=== Result: 15 passed, 0 failed ===
```

- JWT: login 200, no-token 401, invalid-token 401, valid-token 200 ✓
- CRUD: POST 201, GET 200 (item present), PUT 200 (updated), DELETE 204, GET 200 (item absent) ✓
- Eureka: both RESTAURANT-SERVICE instances UP at 8082 and 8085 ✓
- Load balancing: gateway distributes requests across both instances ✓
- Order → Payment via Feign/Eureka: ORD-10013 PAID, PAY-10011 SUCCESS ✓

## Troubleshooting

| Symptom | Fix |
|---------|-----|
| 401 on all requests | Re-login and copy the full token |
| 503 from gateway | Service not registered in Eureka yet — wait 30 s |
| 500 on menu endpoint | Check restaurant-service.log for enum/schema errors |
| Port already in use | Run `.\stop-all.ps1` then `.\start-all.ps1 -DatabaseMode Postgres` |
| H2 rollback needed | Run `.\start-all.ps1 -DatabaseMode H2` — H2 databases in `data/` are preserved |

## 1. Start the services

From a PowerShell window at the project root, start the existing stack if it is not already running:

```powershell
Set-Location 'D:\SOA'
.\start-all.ps1
```

The existing script starts Eureka, the five backend applications, and the frontend. It replaces the service log files when it starts processes. It does not reset the H2 databases. For the API tests below, the frontend is optional.

Open a second PowerShell window for the additional Restaurant Service instance:

```powershell
Set-Location 'D:\SOA'
$env:SPRING_APPLICATION_JSON = '{"server":{"port":8085},"spring":{"datasource":{"url":"jdbc:h2:mem:restaurant-review-8085;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"}}}'
.\mvnw.cmd -B -f .\restaurant-service\pom.xml spring-boot:run
```

This uses the Maven Wrapper at the project root, overrides only the second process, and leaves `restaurant-service\src\main\resources\application.yml` unchanged. The configured instance ID includes the port, so Eureka should show `RESTAURANT-SERVICE:8082` and `RESTAURANT-SERVICE:8085`. Keep this terminal open during the demo. Stop the second process with Ctrl+C; its in-memory data disappears when it exits.

## 2. Confirm Eureka and gateway discovery

In Postman, send:

```http
GET http://localhost:8761/eureka/apps
Accept: application/json
```

Find the `RESTAURANT-SERVICE` entry. It should contain two instances, both `UP`, with IDs and ports `RESTAURANT-SERVICE:8082` / `8082` and `RESTAURANT-SERVICE:8085` / `8085`.

The gateway route is already configured as `lb://RESTAURANT-SERVICE` for `/api/restaurants/**`. The API Gateway includes Spring Cloud LoadBalancer through its existing Gateway dependency. No route or dependency change is needed.

## 3. Obtain and use a JWT

Set local Postman variables such as `baseUrl` = `http://localhost:8080`, `email`, `password`, and `token`. Keep credentials and the token in a local Postman environment; do not export or commit them.

Send the existing public login endpoint:

```http
POST {{baseUrl}}/api/auth/login
Content-Type: application/json
```

```json
{
  "email": "{{email}}",
  "password": "{{password}}"
}
```

Expected: **200 OK** with a `token` field. Copy its value into the local `token` variable, or use the collection's login test script to save it. Do not paste a real token into this guide or a committed collection.

For protected requests, add:

```http
Authorization: Bearer {{token}}
```

Authentication checks:

| Request | Expected |
|---|---:|
| `GET {{baseUrl}}/api/restaurants` with no Authorization header | 401 Unauthorized |
| `GET {{baseUrl}}/api/restaurants` with `Authorization: Bearer invalid.invalid.invalid` | 401 Unauthorized |
| `GET {{baseUrl}}/api/restaurants` with the valid token | 200 OK and the restaurant list |

The gateway validates the JWT, and Restaurant Service also validates JWTs when called directly.

## 4. Menu-item CRUD checks

First get a restaurant ID; do not assume the first item ID in the menu:

```http
GET {{baseUrl}}/api/restaurants
Authorization: Bearer {{token}}
```

Expected: **200 OK**. Set `restaurantId` from a returned restaurant. Use `direct8082` = `http://localhost:8082` for the CRUD sequence so all writes use the original file-backed database, even when 8085 is registered.

### Create

```http
POST {{direct8082}}/api/restaurants/{{restaurantId}}/menu
Authorization: Bearer {{token}}
Content-Type: application/json
```

```json
{
  "name": "Review 2 Temporary Item",
  "description": "Temporary item for the Review 2 CRUD check",
  "category": "STARTER",
  "price": 275.00,
  "vegetarian": false,
  "available": true
}
```

Expected: **201 Created**. Save the returned `id` as `menuItemId`; do not hardcode an ID.

### Read

```http
GET {{direct8082}}/api/restaurants/{{restaurantId}}/menu
Authorization: Bearer {{token}}
```

Expected: **200 OK** with a JSON array containing the newly created item.

### Update

```http
PUT {{direct8082}}/api/restaurants/{{restaurantId}}/menu/{{menuItemId}}
Authorization: Bearer {{token}}
Content-Type: application/json
```

```json
{
  "name": "Review 2 Temporary Item Updated",
  "description": "Updated temporary item",
  "category": "STARTER",
  "price": 299.00,
  "vegetarian": false,
  "available": true
}
```

Expected: **200 OK** with the updated item. Confirm the updated name and price in the response or a subsequent menu GET.

### Delete and verify absence

```http
DELETE {{direct8082}}/api/restaurants/{{restaurantId}}/menu/{{menuItemId}}
Authorization: Bearer {{token}}
```

Expected: **204 No Content**.

Repeat the menu GET. Expected: **200 OK**, and the temporary item is absent. This sequence creates and deletes only its own temporary record; it does not delete a seeded item.

The request DTO requires a nonblank `name`, `category`, and `price`. Valid categories are `STARTER`, `MAIN_COURSE`, `DESSERT`, and `BEVERAGE`. Invalid input returns **400**. Unknown restaurant or item IDs return **404**.

## 5. Demonstrate load balancing through the gateway

Set `direct8085` = `http://localhost:8085`. Create a marker only in the second instance's in-memory database:

```http
POST {{direct8085}}/api/restaurants/{{restaurantId}}/menu
Authorization: Bearer {{token}}
Content-Type: application/json
```

```json
{
  "name": "LB Marker 8085",
  "description": "Temporary marker for the load-balancing demo",
  "category": "BEVERAGE",
  "price": 1.00,
  "vegetarian": true,
  "available": true
}
```

Expected: **201 Created**. Confirm directly that `GET {{direct8085}}/api/restaurants/{{restaurantId}}/menu` contains the marker and `GET http://localhost:8082/api/restaurants/{{restaurantId}}/menu` does not. Both direct GETs should return **200 OK** with the JWT.

Allow the gateway's Eureka/LoadBalancer registry cache to refresh after 8085 registers. Then send this request 10–12 times in Postman:

```http
GET {{baseUrl}}/api/restaurants/{{restaurantId}}/menu
Authorization: Bearer {{token}}
```

Each response should be **200 OK**. A response containing `LB Marker 8085` came from 8085; one without it came from 8082. Seeing both forms demonstrates that the gateway reached both instances. The marker exists only in the temporary in-memory database and disappears when the 8085 process stops.

## Troubleshooting

- **H2 file already in use:** The second process is using the default file URL. Stop only that second process and restart it with the `SPRING_APPLICATION_JSON` command above. Do not delete or reset `restaurant-service\data`.
- **8085 does not start:** Check that port 8085 is free, that Eureka is running on 8761, and that the Maven command was run from `D:\SOA` with the root `mvnw.cmd`.
- **Eureka shows only one restaurant instance:** Confirm 8085 is healthy, wait for Eureka registration, then refresh `GET /eureka/apps`.
- **Gateway does not show the marker yet:** Wait for its Eureka/LoadBalancer cache refresh and retry. Confirm direct 8085 contains the marker and direct 8082 does not.
- **401:** Obtain a fresh token from `POST /api/auth/login`; send exactly `Authorization: Bearer {{token}}`. Missing, malformed, expired, or invalid-signature tokens are rejected.
- **503 from the gateway:** The target instance is not currently reachable or registered. Check both restaurant ports and the Eureka registry.
- **CRUD update cannot find a newly created item while both instances run:** The test instances intentionally have separate databases. Send the CRUD sequence directly to 8082 as shown above; do not assume a write routed to one instance is visible in the other.

## Verification recorded for this run

- Restaurant Service and API Gateway Maven `package` builds succeeded. The full root Maven `test` reactor succeeded across all modules; Maven reported no test sources to run.
- JWT checks through the gateway returned login 200, no-token 401, invalid-token 401, and valid-token restaurant-list 200.
- Direct CRUD against 8082 returned POST 201, GET 200 with item found, PUT 200 with changed values, DELETE 204, and GET 200 with the item absent. The created ID was captured from the POST response.
- Eureka reported both restaurant instances `UP` at ports 8082 and 8085.
- Twelve gateway menu reads returned six marker-present and six marker-absent responses, with zero errors, demonstrating requests reached both instances.
- `verify.ps1` was not run in this pass because inspection showed it creates order/payment records and removes `FRONTEND\dist`; the targeted checks above covered the requested APIs without those side effects.
