# DemandBite - Demand-Driven Food Delivery & Order Orchestration System

**Project code:** PS014
**Type:** Microservices application (Spring Boot + Spring Cloud + React)

DemandBite is a food delivery platform built as **five independent Spring Boot microservices** behind
a **Spring Cloud Gateway**, discovered through **Netflix Eureka**, secured with **JWT**, and consumed
by a **React (Vite)** single-page application. A customer can register, login, browse restaurants,
open a menu, place an order, pay through the (mock) payment service and track the order status.

---

## 1. Architecture

```
                     DEMANDBITE REACT FRONTEND  (Vite, http://localhost:5173)
                                      |
                                      |  axios + "Authorization: Bearer <JWT>"
                                      v
                          API GATEWAY  :8080   (Spring Cloud Gateway)
                          routes with lb://   + JWT edge filter + CORS
                                      |
         +--------------+-------------+-------------+--------------+
         |              |                           |              |
         v              v                           v              v
   AUTH SERVICE   RESTAURANT SERVICE          ORDER SERVICE   PAYMENT SERVICE
     :8081             :8082                      :8083            :8084
   register/login    restaurants/menus        order + status   mock payment
   BCrypt + JWT      sample data + CRUD       orchestration    PAY-10001 records
         |              |                           |              ^
         |              |      Feign (service discovery) ----------+
         |              |                           |
         +--------------+-------------+-------------+
                                      v  register + heartbeat
                              EUREKA SERVER  :8761
                       (service registry + dashboard)
```

### Microservices overview

| Service | Eureka name | Port | Responsibility |
|---------|-------------|------|----------------|
| `eureka-server` | `EUREKA-SERVER` | 8761 | Service registry and dashboard |
| `api-gateway` | `API-GATEWAY` | 8080 | Single entry point, routing, JWT validation at the edge, CORS |
| `auth-service` | `AUTH-SERVICE` | 8081 | Register, login, BCrypt hashing, JWT issuing, user profile |
| `restaurant-service` | `restaurant-service` | `RESTAURANT-SERVICE` | 8082 + 8085 | Restaurants + menus (listing, search, menu CRUD) — two load-balanced instances |
| `order-service` | `ORDER-SERVICE` | 8083 | Place orders, order status machine, calls payment + restaurant |
| `payment-service` | `PAYMENT-SERVICE` | 8084 | Development mock payment processor + payment records |
| `FRONTEND` | - | 5173 | React UI (home, restaurants, cart, checkout, orders, profile) |

---

## 2. Technology stack

### Backend

| Technology | Version | Used for |
|-----------|---------|----------|
| Java | 17 (Temurin) | Language / runtime |
| Spring Boot | 3.3.6 | Application framework |
| Spring Cloud | 2023.0.3 | BOM for the cloud components below |
| Spring Cloud Netflix Eureka | (via BOM 4.1.3) | Service registry + discovery client |
| Spring Cloud Gateway | (via BOM 4.1.5) | Reactive API Gateway (WebFlux/Netty) |
| Spring Cloud OpenFeign | (via BOM 4.1.3) | Order -> Payment / Restaurant calls through Eureka |
| Spring Security | 6.x | Stateless security, `SecurityFilterChain`, BCrypt |
| JJWT (io.jsonwebtoken) | 0.12.6 | JWT signing (HS256) and verification |
| Hibernate / Spring Data JPA | (via Boot) | Persistence |
| H2 | (via Boot 2.2.224) | Local file databases (easy to switch to MySQL) |
| Maven | 3.9.12 | Build tool (one `pom.xml` per service) |

### Frontend

| Technology | Version |
|-----------|---------|
| React | 18.3 |
| Vite | 5.4 |
| React Router | 6.26 |
| Axios | 1.7 (request + response interceptors) |
| CSS | hand-written design system (`src/index.css`), no UI framework required |

### Ports

| Component | URL |
|-----------|-----|
| Eureka dashboard | http://localhost:8761 |
| API Gateway (all frontend / Postman traffic) | http://localhost:8080 |
| Auth Service (direct) | http://localhost:8081 |
| Restaurant Service (direct) | http://localhost:8082 |
| Order Service (direct) | http://localhost:8083 |
| Payment Service (direct) | http://localhost:8084 |
| React frontend (Vite dev server) | http://localhost:5173 |
| H2 consoles | http://localhost:8081/h2-console (and :8082, :8083, :8084) |

H2 console login: JDBC URL `jdbc:h2:file:./data/quickbite-<service>`, user `sa`, empty password.

## 3. Folder structure

```
D:\SOA
├── pom.xml                            # aggregator POM (builds all six services at once)
├── README.md                          # this file
├── REVIEW_1.md                        # technical material for review rubrics 2, 3 and 4
├── POSTMAN_TESTING.md                 # exact Postman steps with expected responses
├── postman_collection.json            # importable Postman collection (24 requests, 5 folders)
├── build-all.ps1                      # builds every backend service
├── start-all.ps1                      # starts Eureka + all services + the React frontend, waits for registration
├── stop-all.ps1                       # stops every DemandBite process (backend services + frontend)
├── verify.ps1                         # automatic end-to-end check of the whole system
├── mvnw, mvnw.cmd                     # Maven Wrapper - builds with Maven 3.9.12, no global Maven needed
├── .mvn\wrapper\maven-wrapper.properties  # wrapper configuration (pins the Maven version)
├── logs\                              # created by start-all.ps1 (one log file per service)
│
├── eureka-server\
│   ├── pom.xml
│   └── src\main\java\com\quickbite\eureka\EurekaServerApplication.java
│
├── api-gateway\
│   ├── pom.xml
│   └── src\main\java\com\quickbite\gateway\
│       ├── ApiGatewayApplication.java
│       ├── config\JwtProperties.java
│       ├── filter\JwtAuthenticationFilter.java      # global JWT filter + 401 handling
│       └── security\JwtTokenValidator.java, AuthenticatedUser.java, JwtValidationException.java
│
├── auth-service\
│   ├── pom.xml
│   └── src\main\java\com\quickbite\auth\
│       ├── AuthServiceApplication.java
│       ├── config\JwtProperties.java, DemoDataInitializer.java
│       ├── controller\AuthController.java
│       ├── dto\RegisterRequest.java, LoginRequest.java, AuthResponse.java, UserResponse.java
│       ├── entity\User.java, Role.java
│       ├── exception\ApiError.java, GlobalExceptionHandler.java,
│       │            EmailAlreadyRegisteredException.java, InvalidCredentialsException.java,
│       │            ResourceNotFoundException.java
│       ├── repository\UserRepository.java
│       ├── security\JwtService.java, JwtAuthenticationFilter.java, SecurityConfig.java,
│       │            JsonAuthenticationEntryPoint.java, AuthenticatedUser.java, IssuedToken.java
│       └── service\AuthService.java
│
├── restaurant-service\
│   ├── pom.xml
│   └── src\main\java\com\quickbite\restaurant\
│       ├── RestaurantServiceApplication.java
│       ├── config\RestaurantDataInitializer.java     # 4 sample restaurants + menus
│       ├── controller\RestaurantController.java
│       ├── dto\RestaurantSummary.java, RestaurantDetail.java, MenuItemResponse.java, MenuItemRequest.java
│       ├── entity\Restaurant.java, MenuItem.java, MenuCategory.java
│       ├── exception\ApiError.java, GlobalExceptionHandler.java, ResourceNotFoundException.java
│       ├── repository\RestaurantRepository.java, MenuItemRepository.java
│       ├── security\JwtTokenValidator.java, JwtAuthenticationFilter.java, SecurityConfig.java,
│       │            JsonAuthenticationEntryPoint.java, AuthenticatedUser.java, JwtValidationException.java
│       └── service\RestaurantService.java
│
├── order-service\
│   ├── pom.xml
│   └── src\main\java\com\quickbite\order\
│       ├── OrderServiceApplication.java             # @EnableFeignClients @EnableDiscoveryClient
│       ├── client\PaymentClient.java, RestaurantClient.java, RestaurantClientResponse.java
│       ├── config\FeignAuthForwardingConfig.java    # forwards the JWT to downstream services
│       ├── controller\OrderController.java
│       ├── dto\PlaceOrderRequest.java, OrderItemRequest.java, OrderResponse.java,
│       │        OrderItemResponse.java, StatusUpdateRequest.java, PaymentRequest.java, PaymentResponse.java
│       ├── entity\Order.java, OrderItem.java, OrderStatus.java, PaymentMethod.java
│       ├── exception\ApiError.java, GlobalExceptionHandler.java, ResourceNotFoundException.java,
│       │            InvalidOrderStateException.java
│       ├── repository\OrderRepository.java
│       ├── security\... (same JWT verification classes as the other services)
│       └── service\OrderService.java                # orchestration + status machine
│
├── payment-service\
│   ├── pom.xml
│   └── src\main\java\com\quickbite\payment\
│       ├── PaymentServiceApplication.java
│       ├── controller\PaymentController.java
│       ├── dto\PaymentRequest.java, PaymentResponse.java
│       ├── entity\Payment.java, PaymentStatus.java, PaymentMethod.java
│       ├── exception\ApiError.java, GlobalExceptionHandler.java, ResourceNotFoundException.java
│       ├── repository\PaymentRepository.java
│       ├── security\... (same JWT verification classes)
│       └── service\PaymentService.java, PaymentProcessor.java, MockPaymentProcessor.java, PaymentOutcome.java
│
└── FRONTEND\
    ├── package.json, vite.config.js, index.html, .env
    └── src\
        ├── main.jsx, App.jsx, index.css
        ├── api\httpClient.js (axios + interceptors), authApi.js, restaurantApi.js, orderApi.js
        ├── context\AuthContext.jsx, CartContext.jsx
        ├── components\Navbar.jsx, Footer.jsx, ProtectedRoute.jsx, RestaurantCard.jsx,
        │              MenuItemCard.jsx, FoodImage.jsx, ui.jsx
        ├── pages\Home.jsx, Restaurants.jsx, RestaurantDetails.jsx, Cart.jsx, Orders.jsx,
        │          Login.jsx, Register.jsx, Profile.jsx, NotFound.jsx
        └── utils\format.js (currency/date formatting, form validation, JWT decoding)
```

Each Spring Boot service has **its own `pom.xml`** and can be built or run on its own; the root
`pom.xml` is only an aggregator so that one Maven command builds all of them.

## 4. Prerequisites

| Tool | Required version | Check |
|------|------------------|-------|
| JDK | 17 or newer | `java -version` |
| Maven | not required | `.\mvnw.cmd -version` uses the project **Maven Wrapper** (Maven 3.9.12). A global Maven 3.9.12 also exists at `D:\apache-maven-3.9.12-bin\apache-maven-3.9.12`, and its `bin` folder is on the user `PATH`, so `mvn -version` works as well |
| Node.js + npm | Node 18+ | `node -v`, `npm -v` |
| Postman | any recent version | for the API demo |
| (optional) MySQL 8 | only if you switch the database | see section 10 |

No Docker is required - everything runs locally as plain Java processes plus the Vite dev server.

---

## 5. How to run (quick start)

Open PowerShell **in `D:\SOA`** and run these two commands.

```powershell
# 1) build all six backend services (first time, or after code changes)
powershell -ExecutionPolicy Bypass -File .\build-all.ps1

# 2a) start with PostgreSQL (default, recommended)
powershell -ExecutionPolicy Bypass -File .\start-all.ps1 -DatabaseMode Postgres

# 2b) start with H2 file databases (fallback / rollback mode)
powershell -ExecutionPolicy Bypass -File .\start-all.ps1 -DatabaseMode H2
```

`start-all.ps1` starts everything **including the frontend**, in the correct order, so no second
terminal is needed. When you are done, stop it all with:

```powershell
powershell -ExecutionPolicy Bypass -File .\stop-all.ps1
```

After the startup script finishes you can open:

| URL | What it shows |
|-----|---------------|
| http://localhost:8761 | Eureka dashboard - all five applications `UP` |
| http://localhost:8080 | the DemandBite API Gateway JSON banner |
| http://localhost:5173 | the React frontend |

`start-all.ps1` starts the services in the correct order, waits until every service has opened its
port, then waits until **all five applications are registered** in the registry, and writes the
console output of each process to `D:\SOA\logs\<name>.log` (the terminal itself only shows the service
URLs and short status lines). A healthy run looks like this:

```
Starting services...

Eureka Server      : http://localhost:8761
API Gateway        : http://localhost:8080
Auth Service       : http://localhost:8081
Restaurant Service : http://localhost:8082
Order Service      : http://localhost:8083
Payment Service    : http://localhost:8084
Frontend           : http://localhost:5173

Started Eureka Server
Started Auth Service
Started Restaurant Service
Started Order Service
Started Payment Service
Started API Gateway
Started Frontend

Waiting for the five applications to register in Eureka...

All five applications are registered in Eureka.

System is ready.

Eureka       : http://localhost:8761
API Gateway  : http://localhost:8080
Frontend     : http://localhost:5173

Stop everything with: .\stop-all.ps1
```

If a process fails to start, the script prints `[FAILED] <service>` together with the last lines of
its log file and names the log file to open (`logs\<service>.log` / `logs\<service>.error.log`) -
errors are never hidden.

`start-all.ps1` also checks the six jars before it starts anything: if a module has not been built
yet, it runs the Maven Wrapper for **that module only** (output in `logs\build-<service>.log`) and
then continues, so a missing `target` folder is not a reason to fail.

Because the script only returns after every service is discoverable, the first order you place is
charged by `PAYMENT-SERVICE` immediately instead of ending up as `PAYMENT_PENDING`.

### 5.1 Logs

Every process writes its console output to the `logs` folder - there are no extra transcript files:

| File | Written by |
|------|-----------|
| `logs\eureka-server.log` / `.error.log` | Eureka Server |
| `logs\auth-service.log` / `.error.log` | Auth Service |
| `logs\restaurant-service.log` / `.error.log` | Restaurant Service |
| `logs\order-service.log` / `.error.log` | Order Service |
| `logs\payment-service.log` / `.error.log` | Payment Service |
| `logs\api-gateway.log` / `.error.log` | API Gateway |
| `logs\frontend.log` / `.error.log` | React / Vite dev server |

To follow a log live while you work:

```powershell
Get-Content D:\SOA\logs\api-gateway.log -Tail 40 -Wait
```

`start-all.ps1` also writes `logs\service-pids.json` - the process ids it started - so that
`stop-all.ps1` can shut down exactly those processes and nothing else. The file is deleted again by
`stop-all.ps1`.

Maven does not have to be installed or on `PATH`: every script uses the **project Maven Wrapper**
(`.\mvnw.cmd`), which is pinned to Maven 3.9.12 in `.mvn\wrapper\maven-wrapper.properties` and
downloads that version into `%USERPROFILE%\.m2\wrapper\dists` on first use. `build-all.ps1` prints
`Using the project Maven Wrapper: ...` when it takes that path; to build by hand you can equally run

```powershell
.\mvnw.cmd clean package -DskipTests
```

### 5.2 Starting services manually (one terminal per service)

```powershell
cd D:\SOA\eureka-server      ; java -jar target\eureka-server-1.0.0.jar
cd D:\SOA\auth-service       ; java -jar target\auth-service-1.0.0.jar
cd D:\SOA\restaurant-service ; java -jar target\restaurant-service-1.0.0.jar
cd D:\SOA\order-service      ; java -jar target\order-service-1.0.0.jar
cd D:\SOA\payment-service    ; java -jar target\payment-service-1.0.0.jar
cd D:\SOA\api-gateway        ; java -jar target\api-gateway-1.0.0.jar
```

Order to start: **Eureka first**, then the business services, then the gateway.

### 5.3 Running from VS Code / Eclipse

Each service is a normal Spring Boot project - open the folder `D:\SOA\<service>`, find the
`*Application.java` class and run it as a Java application. Start `EurekaServerApplication` first.

### 5.4 Frontend

`start-all.ps1` already starts the frontend. To run it on its own (for example while developing
React code):

```powershell
cd D:\SOA\FRONTEND
npm install       # install dependencies (React, Vite, Router, Axios)
npm run dev       # development server on http://localhost:5173
npm run build     # production build into .\dist
npm run preview   # serve the production build locally
```

The frontend reads the gateway URL from `.env` (`VITE_API_BASE_URL=http://localhost:8080`).

---

## 6. Databases and demo data

* Each service uses its **own H2 file database** so the services stay independent:

| Service | File | Seeded data |
|---------|------|-------------|
| auth-service | `auth-service\data\quickbite-auth.mv.db` | demo users (see below) |
| restaurant-service | `restaurant-service\data\quickbite-restaurant.mv.db` | 4 restaurants + 23 menu items |
| order-service | `order-service\data\quickbite-order.mv.db` | none (created by you) |
| payment-service | `payment-service\data\quickbite-payment.mv.db` | none (created by orders) |

* Demo accounts created automatically on first start of the auth service:

| Email | Password | Role |
|-------|----------|------|
| `demo@demandbite.com` | `Demo@123` | USER |

  The `admin@demandbite.com` account is **not** seeded automatically. Create an admin account
  once using the `AdminBootstrapRunner` (set `QUICKBITE_ADMIN_BOOTSTRAP_ENABLED=true`,
  `QUICKBITE_ADMIN_EMAIL`, and `QUICKBITE_ADMIN_PASSWORD` environment variables for one startup,
  then disable again). Alternatively promote an existing user via
  `PUT /api/auth/admin/users/{id}/role` with an existing ADMIN JWT.

* Sample restaurants created automatically by the restaurant service:
  **DemandBite Biryani House** (Hyderabad), **Pizza Corner** (Bengaluru),
  **South Indian Kitchen** (Chennai), **Burger Junction** (Hyderabad).

* **Reset the demo data**: stop the services and delete the `data` folder of the service concerned
  (for example `Remove-Item -Recurse -Force D:\SOA\auth-service\data`).

## 7. API endpoints

All URLs below are called on the **API Gateway** (`http://localhost:8080`) unless stated otherwise.
"JWT" means the request needs `Authorization: Bearer <token>`.

### Auth Service (`/api/auth`)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/auth/register` | public | Register a user (201, returns the stored user) |
| POST | `/api/auth/login` | public | Login and receive the JWT (200) |
| GET | `/api/auth/me` | JWT | Profile of the caller, read from the JWT |
| GET | `/api/auth/health` | public | Liveness probe |

### Restaurant Service (`/api/restaurants`)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/api/restaurants?search=&cuisine=` | JWT | List / search restaurants |
| GET | `/api/restaurants/{id}` | JWT | Restaurant details including the menu |
| GET | `/api/restaurants/{id}/menu` | JWT | Menu items of a restaurant |
| POST | `/api/restaurants/{id}/menu` | JWT | Add a menu item (201) |
| PUT | `/api/restaurants/{id}/menu/{itemId}` | JWT | Update a menu item |
| DELETE | `/api/restaurants/{id}/menu/{itemId}` | JWT | Delete a menu item (204) |

### Order Service (`/api/orders`)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/orders` | JWT | Place an order (201); triggers the payment call, `userId` comes from the JWT |
| GET | `/api/orders` | JWT | All orders (demo / admin view) |
| GET | `/api/orders/{id}` | JWT | Order by database id or order code (`ORD-10001`) |
| GET | `/api/orders/user/{userId}` | JWT | Orders of one customer (own id, or any id for ADMIN) |
| PUT | `/api/orders/{id}/status` | JWT | Status change: `ACCEPTED`, `REJECTED`, `CONFIRMED` ... (409 on invalid transition) |
| POST | `/api/orders/{id}/pay` | JWT | Retry the payment of a `PAYMENT_PENDING` order |

### Payment Service (`/api/payments`)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/payments` | JWT | Process a (mock) payment, returns `PAY-10001` |
| GET | `/api/payments/{id}` | JWT | Payment by payment id or database id |
| GET | `/api/payments/order/{orderId}` | JWT | All payment attempts of an order |

Order status values: `PENDING`, `ACCEPTED`, `REJECTED`, `PAYMENT_PENDING`, `PAID`, `CONFIRMED`.

### Error format (all services)

```json
{
  "timestamp": "2026-09-27T18:05:02.184+05:30",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed. Please correct the highlighted fields.",
  "path": "/api/auth/register",
  "fieldErrors": { "email": "Email must be in the format name@domain.com (example: student@gmail.com)" }
}
```

Typical status codes: **201** created, **200** ok, **204** deleted, **400** validation,
**401** missing/invalid JWT or wrong credentials, **403** not your resource, **404** not found,
**409** duplicate email or invalid status transition, **503** downstream service unreachable.

---

## 8. JWT flow and configuration

```
REGISTER          LOGIN                        PROTECTED REQUEST
React/Postman     React/Postman                Client
   |                 |                            |  Authorization: Bearer <JWT>
   v                 v                            v
Auth Service      Auth Service               API Gateway  -> signature + expiry check
   |                 |                            |             (401 when invalid)
save user         verify BCrypt hash             v
                  sign JWT (HS256)          Microservice -> validates again -> 200 OK
                      |
                  return { token, tokenType: "Bearer", ... }
```

| Setting | Value (development) | File |
|---------|---------------------|------|
| Signing algorithm | HS256 (HMAC-SHA256) | `JwtService` (auth-service) |
| Secret | `quickbite-dev-secret-key-please-change-in-production-2026` | `quickbite.jwt.secret` in every service's `application.yml` |
| Expiry | 24 hours (`86400000` ms) | `quickbite.jwt.expiration-ms` |
| Issuer | `quickbite-auth-service` | `quickbite.jwt.issuer` |
| Claims | `sub` (email), `uid`, `name`, `role`, `iss`, `iat`, `exp` | `JwtService.issueToken` |
| Password hashing | BCrypt | `SecurityConfig.passwordEncoder()` |

> The secret is a development value committed for a college project. For a real deployment set
> `QUICKBITE_JWT_SECRET` as an environment variable (Spring Boot maps it to `quickbite.jwt.secret`).
>
> **Note:** the shared JWT settings deliberately keep their original `quickbite.jwt.*` property names
> (and the `quickbite-auth-service` issuer claim) so that tokens issued before the rename to
> DemandBite stay valid. Only user-visible branding was renamed - the wire format and the
> configuration contract between the five services are unchanged.

Where JWT is implemented:

| File | Role |
|------|------|
| `auth-service/.../security/JwtService.java` | creates and verifies tokens |
| `auth-service/.../security/JwtAuthenticationFilter.java` | reads the header, sets the SecurityContext |
| `api-gateway/.../filter/JwtAuthenticationFilter.java` | global edge filter (401 / pass-through) |
| `api-gateway/.../security/JwtTokenValidator.java` | signature + expiry verification |
| `restaurant/order/payment .../security/JwtTokenValidator.java` | independent verification in each service |
| `FRONTEND/src/api/httpClient.js` | Axios interceptor adds the Bearer header and handles 401 |

---

## 9. Service discovery (Eureka)

* Registry: http://localhost:8761 (dashboard) and http://localhost:8761/eureka/apps (JSON).
* Registration names: `API-GATEWAY`, `AUTH-SERVICE`, `RESTAURANT-SERVICE`, `ORDER-SERVICE`,
  `PAYMENT-SERVICE`. Heartbeat every 10 s, lease expiry 30 s, self-preservation disabled
  (development) so the dashboard updates quickly.
* The gateway routes with `lb://SERVICE-NAME` (Spring Cloud LoadBalancer resolves a healthy
  instance from Eureka).
* Inter-service calls use Feign with the service name only:

```java
@FeignClient(name = "PAYMENT-SERVICE")
public interface PaymentClient {
    @PostMapping("/api/payments")
    PaymentResponse processPayment(@RequestBody PaymentRequest request);
}
```

## 10. Frontend (React + Vite)

### Pages and routes

| Route | Page | Access |
|-------|------|--------|
| `/` | Home - hero, search, categories, featured restaurants, "how an order flows" | public (restaurant preview needs login) |
| `/login` | Login with email + password validation and a demo-account shortcut | public |
| `/register` | Register with name / email / password / confirm-password validation | public |
| `/restaurants` | Restaurant listing, search box, cuisine filter chips | JWT |
| `/restaurants/:id` | Restaurant details + menu grouped by category, add to cart | JWT |
| `/cart` | Cart, quantity controls, delivery address, payment method, place order | JWT |
| `/orders` | Order history with status badges, payment details, "Pay now" retry | JWT |
| `/profile` | Account details (name, email, role, cart count) and logout | JWT |
| `*` | Not found page | public |

### Authentication state

* `AuthContext` holds the token + user, calls `POST /api/auth/login`, and persists them in
  `localStorage` (`demandbite.token`, `demandbite.user`).
* `httpClient.js` (Axios) adds `Authorization: Bearer <token>` to every request; on a `401` it clears
  the session, fires a `demandbite:unauthorized` event and the UI returns to the login page.
* `ProtectedRoute` redirects unauthenticated visitors to `/login` and remembers the page they wanted.
* Logout clears the token, the user and the cart.
* The whole app talks **only** to `http://localhost:8080` (the gateway) - never to a microservice
  directly. The gateway CORS configuration allows `http://localhost:*`.
* Cart state (`CartContext`) is kept in `localStorage`; a cart can only contain dishes from one
  restaurant (with a "start new cart" confirmation), like a real food delivery app.

### Validation in the register form (mirrors the backend)

| Field | Rule |
|-------|------|
| Name | required, at least 2 characters |
| Email | required, must match `name@domain.com` (`student@gmail` is rejected) |
| Password | required, minimum 8 characters |
| Confirm password | must equal the password |

---

## 11. Review 1 demo sequence

| Step | Action | Expected |
|------|--------|----------|
| 1 | `powershell -File .\start-all.ps1` | six services start, logs written to `logs\`, and the script returns only after all five applications are registered |
| 2 | Open http://localhost:8761 | `API-GATEWAY`, `AUTH-SERVICE`, `RESTAURANT-SERVICE`, `ORDER-SERVICE`, `PAYMENT-SERVICE` registered |
| 3 | Postman `POST http://localhost:8080/api/auth/register` with `{"name":"Narasimha","email":"student@gmail.com","password":"Password@123"}` | **201 Created** |
| 4 | Postman `POST http://localhost:8080/api/auth/login` with `{"email":"student@gmail.com","password":"Password@123"}` | **200 OK** and the **JWT is visible** in the response |
| 5 | Copy the JWT | - |
| 6 | Postman `GET http://localhost:8080/api/restaurants` **without** token | **401 Unauthorized** |
| 7 | Postman: the same call with **Bearer Token** = the JWT | **200 OK** + 4 restaurants |
| 8 | Postman `POST /api/orders` with the token | **201**, status `PAID`, `paymentId` such as `PAY-10130` - order -> payment through Eureka |
| 9 | Browser http://localhost:5173 -> Register -> Login | the navbar shows the logged-in user |
| 10 | Browse restaurants -> open a menu -> add dishes -> Checkout -> Place order | confirmation card with order code, `PAID` badge and payment id |
| 11 | Orders page | order history with status badges |
| 12 | Profile page | the account details (name, email, role) - the JWT itself is never shown in the UI |
| 13 | (Optional) stop `payment-service` and place an order | order saved as `PAYMENT_PENDING`; after restarting the service "Pay now" makes it `PAID` |

Automated check of steps 3-8 and more (the script waits for the five registrations itself, so the
order it places is charged on the first attempt):

```powershell
powershell -ExecutionPolicy Bypass -File .\verify.ps1
```

Verified on this machine (PostgreSQL mode) - **15 passed, 0 failed**:

```
=== DemandBite verification ===
Gateway: http://localhost:8080

  [PASS] GET / (API Gateway root endpoint) - expected 200 with the DemandBite gateway banner, got 200
  [PASS] Eureka registry (all five applications) - registered applications: API-GATEWAY, AUTH-SERVICE, ORDER-SERVICE, PAYMENT-SERVICE, RESTAURANT-SERVICE
  [PASS] POST /api/auth/register - expected 201, got 201
  [PASS] Invalid email rejected - expected 400, got 400
  [PASS] POST /api/auth/login returns a JWT - token: eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJyZXZpZXc...
  [PASS] GET /api/restaurants WITHOUT JWT - expected 401, got 401
  [PASS] GET /api/restaurants WITH JWT - expected 200, got 200 (first restaurant: Spice Garden)
  [PASS] GET /api/restaurants/1/menu - expected 200, got 200
  [PASS] GET /api/auth/me (JWT identity) - expected 200, got 200
  [PASS] POST /api/orders (order -> payment via Eureka) - order ORD-10013 | status PAID | paymentId PAY-10011 | total 410
  [PASS] GET /api/payments/{paymentId} - expected 200, got 200
  [PASS] GET /api/orders/user/{userId} - expected 200, got 200
  [PASS] Frontend dev server (http://localhost:5173) - expected the Vite dev server to serve the React index page
  [PASS] Frontend branding shows DemandBite - expected the served HTML to contain the DemandBite title/description
  [PASS] Frontend production build (npm run build) - vite build completed successfully

=== Result: 15 passed, 0 failed ===
```

The check runs against the live system, so the order code and payment id increase with every run.

Step-by-step Postman documentation: **`POSTMAN_TESTING.md`**.
Rubric material: **`REVIEW_1.md`**.

## 12. Troubleshooting

| Symptom | Cause / fix |
|---------|-------------|
| `503 Service Unavailable` from the gateway | The target service is not registered in Eureka yet. `start-all.ps1` waits for the five registrations before it exits - if you started services manually, wait ~30 s and check the dashboard. |
| An order is stored as `PAYMENT_PENDING` with no `paymentId` | `PAYMENT-SERVICE` was not discoverable when the order was placed (graceful degradation). Retry with `POST /api/orders/{code}/pay`, or from the UI with **Pay now** on the Orders page. |
| Both `GET /api/restaurants` calls fail | Check the API Gateway is up (`logs\api-gateway.log`) and that the whole stack is running (six `java` processes). |
| `401` on every protected call | No token or an expired token. Login again and copy the whole token. |
| `500` on `/api/auth/login` | Stale H2 schema. Stop the services, delete `auth-service\data`, restart. |
| Service fails to start in Postgres mode with `SchemaManagementException` | The PostgreSQL schema is out of date. Run the migration SQL in `backups/postgres-schema/` against the relevant database, then restart. |
| `Port 8080 already in use` | Run `.\stop-all.ps1`, then `.\start-all.ps1`. |
| Frontend shows "Cannot reach DemandBite right now" | The backend is not reachable - check `logs\api-gateway.log` and that the whole stack is running. |
| Eureka shows a service as `DOWN` | That instance crashed; read its log file and restart it. |
| `npm install` fails | Ensure Node 18+; delete `node_modules` and `package-lock.json`, then retry. |
| `logs\<service>.log` stays at `0` bytes although the service is up | The JVM buffers the console output that is redirected into the file, so a quiet service writes nothing until enough output has accumulated (Eureka, the gateway and Auth fill the file quickly; the other services after some traffic). Liveness is better checked with `http://localhost:8081..8084/actuator/health` or the Eureka dashboard, where every instance shows `UP`. |
| `mvn : The term 'mvn' is not recognized` | Maven is not on the `PATH` of that terminal. You never need it: `.\mvnw.cmd` (project Maven Wrapper) and `.\build-all.ps1` resolve Maven themselves. To type `mvn` directly, open a **new** terminal (its `bin` folder is on the user `PATH` now) - reload VS Code once, because an old terminal keeps the environment it was started with. |
| Odd characters in the Windows console | The console encoding is Cp1252; the files in `logs\*.log` are UTF-8 and readable. |

Tail a service log:

```powershell
Get-Content D:\SOA\logs\api-gateway.log -Tail 40 -Wait
```

---

## 13. Notes, limitations and things to configure manually

1. **JWT secret** - a development secret is committed in the `application.yml` files. For a real
   deployment set the environment variable `QUICKBITE_JWT_SECRET` (or move it to Spring Cloud Config).
2. **H2 file databases** - development only; deleting `data\` resets a service's data.
3. **Payment service is a mock** - implemented behind the `PaymentProcessor` interface, so no real
   provider is contacted and no money moves.
4. **Passwords** - BCrypt hashed; the hash is never returned by any endpoint.
5. **`GET /api/orders`** returns all orders (useful for the demo). In production it should be limited
   to `ADMIN` - the role is already inside the JWT, so it is a one-line
   `@PreAuthorize("hasRole('ADMIN')")`.
6. **Not implemented (not required for Review 1)**: refresh tokens, gateway rate limiting,
   Resilience4j circuit breakers for the payment call, and restaurant/admin role separation.
7. **MySQL migration** - change `spring.datasource.url`, `driver-class-name`, `username`, `password`
   in the service's `application.yml` (the driver is already managed by Spring Boot) and switch
   `spring.jpa.hibernate.ddl-auto` from `update` to `validate` with Flyway migrations. No Java code
   changes are needed because all access goes through Spring Data JPA repositories.
8. **Manual steps** - only the toolchain is required (JDK 17, Maven, Node.js, Postman). The project
   ships its own **Maven Wrapper** (`mvnw.cmd` + `.mvn\wrapper\maven-wrapper.properties`, pinned to
   Maven 3.9.12), so `.\mvnw.cmd clean package -DskipTests` builds everything even on a machine where
   Maven was never installed; the first run downloads that Maven version into
   `%USERPROFILE%\.m2\wrapper\dists`. `build-all.ps1` prefers the wrapper and only then falls back to
   `mvn` on `PATH` and to well-known install folders (here `D:\apache-maven-3.9.12-bin\apache-maven-3.9.12`,
   whose `bin` folder is on the user `PATH`; `JAVA_HOME` points at the JDK 17 installation). Running a
   single service with `mvn spring-boot:run` is possible but **not** part of the demo - the services
   communicate through Eureka, so they must all be started, in order, with `.\start-all.ps1` (item 9).
9. **Service naming and startup order** - always start the services in the order Eureka -> business
   services -> gateway. `start-all.ps1` enforces this order and additionally waits until all five
   applications are registered, so the first order is charged immediately; the gateway also retries
   route resolution automatically once a service appears in the registry.

---

## 14. Documentation index

| File | Content |
|------|---------|
| `README.md` | This file - architecture, ports, how to run, API list, troubleshooting |
| `REVIEW_1.md` | Review 1 technical material: microservices, Eureka, JWT, API Gateway, demo script, likely questions |
| `POSTMAN_TESTING.md` | Every Postman request with body, expected status and expected response |
| `postman_collection.json` | Importable collection (Auth, Restaurants, Orders, Payments, discovery checks) whose test scripts store the JWT automatically |
| `build-all.ps1`, `start-all.ps1`, `stop-all.ps1` | Build and lifecycle helpers (all PowerShell 5.1 compatible) |
| `mvnw`, `mvnw.cmd`, `.mvn\wrapper\maven-wrapper.properties` | Maven Wrapper - builds the project with Maven 3.9.12 without a globally installed Maven |
| `verify.ps1` | Automated end-to-end verification: Eureka, gateway routes, JWT, orders -> payments, frontend |
| `logs\<service>.log`, `logs\<service>.error.log` | Live console output of every process started by `start-all.ps1` |

---

**DemandBite (PS014)** - microservices, service discovery, JWT authentication, API gateway and a
React frontend. Everything runs locally without Docker.





