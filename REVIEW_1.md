# DemandBite - Review 1 Technical Material (Rubrics 2, 3 and 4)

**Project:** PS014 - Demand-Driven Food Delivery & Order Orchestration System
**Scope of this document:** Microservice Identification & Service Discovery, JWT Authentication,
API Gateway Configuration. (Problem analysis and the DTI/LinkedIn article are intentionally not part
of this file.)

---

## 1. Microservices used

| # | Service | Eureka name | Port | Responsibility (single bounded context) | Database |
|---|---------|-------------|------|------------------------------------------|----------|
| 1 | `eureka-server` | `EUREKA-SERVER` | 8761 | Service registry / discovery server | - |
| 2 | `api-gateway` | `API-GATEWAY` | 8080 | Single entry point, routing, edge JWT validation, CORS | - |
| 3 | `auth-service` | `AUTH-SERVICE` | 8081 | Registration, login, BCrypt password hashing, JWT issuing, user profile | H2 (file) |
| 4 | `restaurant-service` | `RESTAURANT-SERVICE` | 8082 | Restaurants and menus (search, menu CRUD) | H2 (file) |
| 5 | `order-service` | `ORDER-SERVICE` | 8083 | Order orchestration, order status machine, calls payment + restaurant | H2 (file) |
| 6 | `payment-service` | `PAYMENT-SERVICE` | 8084 | Mock payment processing, payment records | H2 (file) |
| 7 | `FRONTEND` | - | 5173 | React (Vite) UI: login, restaurants, menu, cart, checkout, orders, profile | - |

### Why these five business services?

* **Decomposition by business capability** - authentication, restaurant catalogue, ordering,
  payment are four independent capabilities with different data and different change rates.
* **Database per service** - each service owns its own H2 schema; no service reads another
  service's tables. Cross-service data is exchanged only over REST.
* **Independent deployment** - for example the payment provider can be replaced by rebuilding
  only `payment-service` (see the `PaymentProcessor` interface).
* **No shared entities** - the order service keeps only the ids it needs (`restaurantId`,
  `userId`, `paymentId`), not foreign keys into other databases.

### Package structure (clean layering, same in every service)

```
controller   -> REST endpoints, request/response DTOs
service      -> business logic (@Transactional)
repository   -> Spring Data JPA
entity       -> JPA entities + enums
dto          -> Java records used by the API (never the entity itself)
security     -> JwtTokenValidator, JwtAuthenticationFilter, SecurityConfig, entry point
exception    -> ApiError + @RestControllerAdvice GlobalExceptionHandler
config       -> JwtProperties, data initialisers, Feign interceptor
client       -> Feign clients (order-service -> payment / restaurant)
```

---

## 2. Eureka Service Discovery (Rubric 2)

### 2.1 How it works in DemandBite

```
                +-------------------------------+
                |        EUREKA SERVER          |
                |      http://localhost:8761    |
                |  (service registry dashboard) |
                +---------------+---------------+
                      ^   register + heartbeat (every 10 s)
                      |   (lease expiry 30 s)
   +------------------+------------------+-------------------+------------------+
   |                  |                  |                   |                  |
AUTH-SERVICE   RESTAURANT-SERVICE   ORDER-SERVICE      PAYMENT-SERVICE     API-GATEWAY
   :8081             :8082              :8083              :8084              :8080
```

* Server configuration (`eureka-server/application.yml`):
  `register-with-eureka: false`, `fetch-registry: false`,
  `enable-self-preservation: false` (development), `eviction-interval-timer-in-ms: 5000`.
* Client configuration (every service):
  `eureka.client.service-url.defaultZone = http://localhost:8761/eureka/`,
  `instance-id = <SERVICE-NAME>:<port>`,
  `lease-renewal-interval-in-seconds: 10`, `lease-expiration-duration-in-seconds: 30`
  (fast heartbeat so the dashboard updates quickly during the demo).

### 2.2 Where discovery is actually used (not hardcoded)

| Consumer | Target | How |
|----------|--------|-----|
| API Gateway | all services | route URI `lb://AUTH-SERVICE`, `lb://RESTAURANT-SERVICE`, `lb://ORDER-SERVICE`, `lb://PAYMENT-SERVICE` |
| ORDER-SERVICE | PAYMENT-SERVICE | Feign client `@FeignClient(name = "PAYMENT-SERVICE")` |
| ORDER-SERVICE | RESTAURANT-SERVICE | Feign client `@FeignClient(name = "RESTAURANT-SERVICE")` (fills the restaurant name on an order) |

`lb://` and Feign both use Spring Cloud LoadBalancer, which asks Eureka for a healthy instance.
**No IP address or port of a microservice is hardcoded anywhere in the code or in the frontend.**

### 2.3 How to demonstrate it

1. Open **http://localhost:8761** - the "Instances currently registered with Eureka" table shows
   the five applications.
2. Prove discovery is real: stop `payment-service` and place an order - the order is still created
   with status `PAYMENT_PENDING` (the caller could not find an instance). Start the payment service
   again, wait ~30 s, retry with `POST /api/orders/{code}/pay` - the order becomes `PAID`.
3. Machine-readable proof: `GET http://localhost:8761/eureka/apps` with header
   `Accept: application/json` lists `API-GATEWAY`, `AUTH-SERVICE`, `RESTAURANT-SERVICE`,
   `ORDER-SERVICE`, `PAYMENT-SERVICE`.

---

## 3. JWT Authentication (Rubric 3)

### 3.1 Registration flow

```
Postman / React
      |  POST /api/auth/register   { name, email, password }
      v
API GATEWAY (:8080)   <- /api/auth/register is a PUBLIC endpoint
      |
      v
AUTH-SERVICE (:8081)
      |  1. @Valid  -> email must match ^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$
      |  2. duplicate check (existsByEmailIgnoreCase) -> 409 if the email is taken
      |  3. BCryptPasswordEncoder.encode(password)
      |  4. save User (H2)
      v
201 Created  { id, name, email, role, enabled, createdAt }   <- password hash never returned
```

### 3.2 Login flow (JWT issuing)

```
Postman / React
      |  POST /api/auth/login   { email, password }
      v
API GATEWAY (:8080)   <- /api/auth/login is a PUBLIC endpoint
      |
      v
AUTH-SERVICE (:8081)
      |  1. findByEmailIgnoreCase(email)  -> 401 if not found
      |  2. passwordEncoder.matches(rawPassword, storedHash) -> 401 if wrong
      |  3. JwtService.issueToken(user):
      |       sub  = user email
      |       uid  = user id
      |       name = display name
      |       role = USER | ADMIN
      |       iss  = quickbite-auth-service
      |       iat  = now
      |       exp  = now + 24 h            (development expiry)
      |       HS256 signature with the shared secret
      v
200 OK  { "token": "eyJhbGciOiJIUzI1NiJ9...", "tokenType": "Bearer",
          "username": "student@gmail.com", "userId": 3, "role": "USER", ... }
```

### 3.3 Protected request flow

```
Client
  |  GET /api/restaurants
  |  Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
  v
API GATEWAY :8080  ->  JwtAuthenticationFilter (GlobalFilter, highest precedence)
  |                       verifies the HMAC-SHA256 signature and exp
  |                       on success adds headers: X-Auth-User, X-Auth-UserId, X-Auth-Role
  |                       on failure -> 401 JSON, the request is never routed
  v
RESTAURANT-SERVICE :8082
  |  JwtAuthenticationFilter (OncePerRequestFilter) validates the token AGAIN
  |  SecurityConfig: anyRequest().authenticated()
  v
200 OK + restaurant JSON

        no token / expired / tampered token
Client -------------------------------------> API GATEWAY -> 401 Unauthorized
                                          {"status":401,"error":"Unauthorized",
                                           "message":"Access denied: a valid JWT is required..."}
```

Verified results on this machine:

| Scenario | Result |
|----------|--------|
| `POST /api/auth/register` | **201** |
| `POST /api/auth/login` | **200** with a real 3-part JWT |
| `GET /api/restaurants` **without** token (through the gateway) | **401** |
| `GET /api/restaurants` **with** token (through the gateway) | **200** |
| `GET localhost:8082/api/restaurants` without token (bypassing the gateway) | **401** |
| `GET localhost:8082/api/restaurants` with token (direct) | **200** |

### 3.4 Security decisions worth mentioning

* **Passwords**: BCrypt (`BCryptPasswordEncoder`) - one-way hash with a random salt, so the database
  never stores plain text; login uses `passwordEncoder.matches(...)`.
* **Stateless**: `SessionCreationPolicy.STATELESS` and CSRF disabled, because the token itself
  carries the identity (this is what allows horizontal scaling later).
* **Shared secret** (`quickbite.jwt.secret`) is identical in AUTH-SERVICE (signs) and in the
  gateway + the three protected services (verify).
* **Identity comes from the token, not from the request body**: `POST /api/orders` reads `userId`
  and the customer name from the JWT claims, so a client cannot order for another user;
  `GET /api/orders/user/{id}` only allows your own id unless the role is `ADMIN` (else 403).
* **Token propagation**: the Feign interceptor in `order-service` forwards the caller's
  `Authorization` header, so PAYMENT-SERVICE sees the same identity
  (gateway -> order -> payment).
* **Defence in depth**: the gateway rejects invalid tokens and every service validates again.
* Development expiry: 24 h (`quickbite.jwt.expiration-ms: 86400000`).

---

## 4. API Gateway Configuration (Rubric 4)

`api-gateway` uses **Spring Cloud Gateway** (reactive, Netty/WebFlux) and is the only backend
component the React application talks to.

### 4.1 Routes (`api-gateway/src/main/resources/application.yml`)

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: auth-service
          uri: lb://AUTH-SERVICE          # resolved through Eureka, not a hardcoded host
          predicates:
            - Path=/api/auth/**
        - id: restaurant-service
          uri: lb://RESTAURANT-SERVICE
          predicates:
            - Path=/api/restaurants/**
        - id: order-service
          uri: lb://ORDER-SERVICE
          predicates:
            - Path=/api/orders/**
        - id: payment-service
          uri: lb://PAYMENT-SERVICE
          predicates:
            - Path=/api/payments/**
```

| Public URL (port 8080) | Routed to | Auth required |
|------------------------|-----------|---------------|
| `POST /api/auth/register` | AUTH-SERVICE :8081 | no |
| `POST /api/auth/login` | AUTH-SERVICE :8081 | no |
| `GET /api/auth/health` | AUTH-SERVICE :8081 | no |
| `GET /api/auth/me` | AUTH-SERVICE :8081 | **yes** |
| `/api/restaurants/**` (GET, POST, PUT, DELETE) | RESTAURANT-SERVICE :8082 | **yes** |
| `/api/orders/**` (POST, GET, PUT) | ORDER-SERVICE :8083 | **yes** |
| `/api/payments/**` (POST, GET) | PAYMENT-SERVICE :8084 | **yes** |
| `GET /actuator/health` | gateway itself | no |

No path rewriting (`StripPrefix`) is used: the gateway forwards the path unchanged, so the URL used
in Postman is exactly the URL the microservice exposes. This keeps the review demo easy to follow.

### 4.2 Edge authentication filter

`JwtAuthenticationFilter implements GlobalFilter, Ordered` with `HIGHEST_PRECEDENCE + 1`:

1. skips CORS pre-flight (`OPTIONS`) requests,
2. skips non-`/api/**` traffic (actuator, gateway health),
3. allows the public endpoints (`/api/auth/register`, `/api/auth/login`, `/api/auth/health`),
4. requires `Authorization: Bearer <JWT>` for every other `/api/**` request,
5. verifies signature and expiry; on failure returns **401 Unauthorized** as JSON,
6. on success forwards `X-Auth-UserId`, `X-Auth-User`, `X-Auth-Role` headers downstream.

Gateway log lines produced during the demo (proof that the filter runs):

```
JWT accepted for user 'student@gmail.com' (id=3, role=USER) -> GET /api/restaurants
401 Unauthorized -> GET /api/restaurants (no bearer token supplied)
```

### 4.3 CORS for the React dev server

```yaml
globalcors:
  cors-configurations:
    '[/**]':
      allowedOriginPatterns: ["http://localhost:*", "http://127.0.0.1:*"]
      allowedMethods: [GET, POST, PUT, PATCH, DELETE, OPTIONS]
      allowedHeaders: "*"
      allowCredentials: true
      maxAge: 3600
```

That is why the React app on `http://localhost:5173` can call `http://localhost:8080` directly
without needing a Vite proxy.

### 4.4 Why a gateway in this project?

* **Single entry point** - the frontend knows one host and port, not six.
* **Cross-cutting concerns in one place** - authentication, CORS, timeouts, route logging.
* **Service virtualisation** - routes point to `lb://SERVICE-NAME`, so microservices can be moved or
  scaled without touching the frontend.
* **Visibility** - the gateway registers in Eureka as `API-GATEWAY`, so the dashboard shows the
  complete topology.

---

## 5. Architecture diagram

```
                          DEMANDBITE REACT FRONTEND  (Vite, http://localhost:5173)
                                          |
                                          |  axios + "Authorization: Bearer <JWT>"
                                          v
                              API GATEWAY  :8080   (Spring Cloud Gateway)
                              - routing (lb://)      - JWT edge filter
                              - CORS                 - 401 for protected routes
                                          |
             +----------------+-----------+-----------+----------------+
             |                |                       |                |
             v                v                       v                v
      AUTH SERVICE      RESTAURANT SERVICE      ORDER SERVICE     PAYMENT SERVICE
        :8081                :8082                  :8083              :8084
    register/login         restaurants            place order        mock payment
    BCrypt + JWT           menus, CRUD            order status       payment record
             |                |                       |                ^
             |                |                       |  Feign         |
             |                |                       +----------------+
             |                |                    (Eureka resolves PAYMENT-SERVICE)
             |                |                       |
             +----------------+-----------------------+----------------+
                              |  register + heartbeat (every 10 s)
                              v
                      EUREKA SERVER  :8761
                   "Service Discovery" dashboard
             API-GATEWAY, AUTH-SERVICE, RESTAURANT-SERVICE,
             ORDER-SERVICE, PAYMENT-SERVICE

Order status machine:  PENDING -> PAID -> ACCEPTED -> CONFIRMED
                       PENDING -> PAYMENT_PENDING (payment failed/unreachable) -> PAID (retry)
                       PENDING/PAID/ACCEPTED -> REJECTED
```

---

## 6. Postman demo steps (exact sequence)

Full details, request bodies and expected responses: **`POSTMAN_TESTING.md`**.
The automated version of the same steps is `verify.ps1`
(verified result: **15 passed, 0 failed**, order `ORD-10001` -> `PAID` / `PAY-10001`, plus the
API Gateway root endpoint and the React frontend).

| Step | In Postman | Expected |
|------|-----------|----------|
| 1 | Open http://localhost:8761 | the five applications are registered |
| 2 | `POST {{baseUrl}}/api/auth/register` with `{"name":"Narasimha","email":"student@gmail.com","password":"Password@123"}` | **201 Created** |
| 3 | `POST {{baseUrl}}/api/auth/login` with `{"email":"student@gmail.com","password":"Password@123"}` | **200 OK** + **the JWT is visible in the response** |
| 4 | Copy `token` (or let the collection test script store it in `{{token}}`) | - |
| 5 | `GET {{baseUrl}}/api/restaurants` with **no** Authorization header | **401 Unauthorized** |
| 6 | `GET {{baseUrl}}/api/restaurants` with **Authorization: Bearer {{token}}** | **200 OK** + 4 restaurants |
| 7 | `GET {{baseUrl}}/api/restaurants/1/menu` with the token | **200 OK** + menu |
| 8 | `POST {{baseUrl}}/api/orders` with the token | **201 Created**, `status: PAID`, `paymentId` such as `PAY-10130` |
| 9 | `GET {{baseUrl}}/api/payments/{{paymentId}}` with the id from the previous response | **200 OK** (`SUCCESS`) |
| 10 | Register with `student@gmail` (invalid email) | **400 Bad Request** |
| 11 | Open the React app (http://localhost:5173) -> Register -> Login -> Restaurants -> Cart -> Checkout | order placed, status badge shown |

---

## 7. Screenshots to capture for the PPT

1. **Eureka dashboard** - http://localhost:8761 with the five registered applications
   (Rubric 2 evidence).
2. **All services started** - the `logs\` folder or the service consoles.
3. **Postman: register** - 201 Created with the response body.
4. **Postman: login** - 200 OK with the long `token` value clearly visible (zoom/crop on it).
5. **Postman: login response highlighted** - same screenshot with the token field marked.
6. **jwt.io** - the decoded claims (`sub`, `uid`, `name`, `role`, `iss`, `iat`, `exp`).
7. **Postman: GET /api/restaurants WITHOUT token** - 401 Unauthorized with the JSON error body.
8. **Postman: GET /api/restaurants WITH Bearer token** - 200 OK + restaurant JSON.
9. **Postman: POST /api/orders** - 201 with `status: PAID` and `paymentId`.
10. **Gateway log** - the lines `JWT accepted ...` and `401 Unauthorized ...`.
11. **React: home page** (hero + categories) and **login page** with a validation error visible.
12. **React: restaurants list** and **restaurant menu page** (cart badge visible).
13. **React: checkout confirmation** - order code, `PAID` badge and payment id.
14. **React: orders page** - order history with status badges.
15. **React: profile page** - the account details of the logged-in customer (the JWT itself is never displayed in the UI).
16. (Optional) **Payment service stopped** -> order with `PAYMENT_PENDING` -> "Pay now" -> `PAID`.

---

## 8. Short explanation for the faculty (about 3 minutes)

> **"DemandBite is a food delivery and order orchestration system built as five independent Spring Boot
> microservices behind a single API Gateway, with React as the UI.**
>
> **Microservices and discovery (Rubric 2)** - I split the domain by business capability:
> authentication, restaurant catalogue, ordering and payment. Each one owns its own H2 database, has
> its own port and its own Maven build, and registers itself into the Eureka server on port 8761.
> Nothing in my code contains a hardcoded service address: the gateway routes with `lb://SERVICE-NAME`
> and the order service calls the payment service with a Feign client that resolves the name
> PAYMENT-SERVICE through Eureka. In the dashboard you can see the five applications, and if I stop
> the payment service the order is still created and stays in PAYMENT_PENDING instead of failing -
> that is service discovery plus graceful degradation.
>
> **JWT authentication (Rubric 3)** - registration validates the email format and stores the password
> as a BCrypt hash. Login verifies the hash and signs a JWT with HMAC-SHA256 containing the email as
> `sub`, the user id, the name, the role and a 24-hour expiry. Here in Postman you can see the token
> in the login response; if I call the protected restaurants API without it I get 401 Unauthorized,
> and with `Authorization: Bearer <token>` the same call returns 200 OK. The React app stores that
> token, attaches it with an Axios interceptor, and clears the session on logout or on a 401.
>
> **API Gateway (Rubric 4)** - the gateway on port 8080 is the single entry point. It holds the route
> table, the CORS configuration for the React dev server and a global filter that validates the JWT
> before routing, so unauthenticated traffic never reaches a microservice. The services also validate
> the token themselves, which is defence in depth: even if someone calls the restaurant service
> directly on port 8082 without a token it answers 401.
>
> **End-to-end flow** - from the React checkout the order goes to ORDER-SERVICE, which resolves
> RESTAURANT-SERVICE to fill in the restaurant name, calls PAYMENT-SERVICE through Eureka, receives
> SUCCESS with a payment id such as PAY-10129, and updates the order status to PAID; the restaurant side can
> then move it to ACCEPTED and finally CONFIRMED."

---

## 9. Likely questions and short answers

**Q: Where exactly is the JWT generated?**
In `auth-service`, class `JwtService.issueToken(User)`, called by `AuthService.login()` during
`POST /api/auth/login`.

**Q: How is the token verified?**
`JwtTokenValidator` uses jjwt
(`Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token)`) in the gateway and again in
every protected service. Invalid or expired tokens produce 401.

**Q: Why is the signing secret shared?**
We use symmetric HMAC (HS256), so the signer and all verifiers need the same key. In a production
deployment this value would come from an environment variable or a config server; with RS256 the
services would only need the public key.

**Q: What happens if a service is down?**
The gateway returns 503 for that route. Order placement degrades gracefully: the order is stored with
status `PAYMENT_PENDING` and can be retried using `POST /api/orders/{code}/pay`.

**Q: Is the login faked in React?**
No. `POST /api/auth/login` is a real HTTP call: React -> gateway -> AUTH-SERVICE -> H2. The token that
comes back is stored by the frontend (context + localStorage) and sent as `Authorization: Bearer ...`
on every protected call - it is exactly the token Postman receives. It is never rendered on a page.

**Q: How would you switch H2 to MySQL?**
Each service has its own `spring.datasource.*` and JPA settings in `application.yml`, and the MySQL
driver is already managed by the parent POM, so only the URL/driver/credentials change - no Java code
changes are needed. For a real deployment, Flyway migrations and `ddl-auto: validate` would replace
`ddl-auto: update`.

**Q: How is the payment mock replaceable?**
`PaymentService` depends on the `PaymentProcessor` interface; `MockPaymentProcessor` is one
implementation. A real provider becomes a second implementation selected by `@Profile` or
`@ConditionalOnProperty`, without touching the controller or the order service.




