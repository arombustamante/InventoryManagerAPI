# CLAUDE.md — InventoryManagerAPI

Guide to the backend: what the project is and what problem it solves, its business rules, how information flows through it, and what each layer, class and flow does and why.

---

## Project status

**Complete (December 2026).** The project is finished and only needs maintenance:

- All review items are resolved: secrets in environment variables, DTOs, validation, centralized ProblemDetail errors, secure-by-default security, current jjwt API, lowercase packages.
- 32 automated tests pass, and GitHub Actions runs them and builds the Docker image on every push.
- Upgraded to Spring Boot 4.2.0, springdoc 3.3.0 and jjwt 0.13.0 (December 2026), checked with the tests and a full run against MySQL in Docker.
- Docker Compose (MySQL + API), Swagger UI with documented success and error codes, README in English and Spanish with a screenshot, MIT license and repository topics.

New work is not planned. Possible improvements are listed in sections 15 and 16; they are better suited to a new project than to this one.

---

## 1. Project summary

### 1.1 What it is
REST API for managing a product inventory (name, category, stock and price). It is the backend of [`inventory-manager-frontend`](https://github.com/arombustamante/inventory-manager-frontend) (Angular, at `http://localhost:4200`), and together they form the **Inventory Manager** system.

- Users log in with email and password and receive a **JWT**.
- With that token, users with the **`ADMIN`** role can list, view, create, update and delete products.
- Every rule about valid data, access and errors is enforced here; the frontend only repeats some of them to give faster feedback.

### 1.2 The problem it solves
A small business (a shop, a warehouse, a minimarket) that tracks its stock in a spreadsheet or on paper has three problems: the data is in one place only, anyone can change it, and nothing checks that it is valid (negative stock, prices with three decimals, empty names). This API gives that inventory:

- **One source of truth** stored in a database, reachable over HTTP by any client.
- **Controlled access:** only authenticated administrators can read or change it.
- **Always-valid data:** every write is validated, and money is stored without rounding errors.
- **Predictable errors:** every failure answers with the same JSON format (ProblemDetail), so a client can show a clear message.

### 1.3 Who uses it
| Actor | What they do |
|---|---|
| Administrator (`ADMIN`) | Logs in through the frontend or Swagger and manages the products |
| Operator of the server | Sets the `.env` (database, JWT key, first admin) and starts it with Docker |
| Developer | Reads the API in Swagger UI, runs the tests, extends it |

### 1.4 Scope
- **Included:** login with JWT, product CRUD, validation, centralized errors, Swagger documentation, Docker, CI.
- **Not included:** sign-up and user management, more roles, pagination and server-side filters, stock movement history, multiple warehouses, suppliers or sales. See section 16.

### 1.5 The whole system
```
┌──────────────────────┐   HTTP + JSON    ┌──────────────────────┐   JDBC / SQL   ┌──────────┐
│ inventory-manager-   │ ───────────────► │ InventoryManagerAPI  │ ─────────────► │ MySQL 8.4│
│ frontend (Angular)   │   Bearer JWT     │ (Spring Boot, :8080) │                │ product, │
│ :4200, the browser   │ ◄─────────────── │  this repository     │ ◄───────────── │ user     │
└──────────────────────┘ JSON/ProblemDetail└──────────────────────┘               └──────────┘
          ▲                                          ▲
          │ the administrator                        │ Swagger UI (/swagger-ui.html), curl
```
The frontend computes the dashboard, report and filters in the browser from `GET /api/products`; the API only stores and validates products.

---

## 2. Commands

| Action | Command |
|---|---|
| Run the tests (no MySQL needed) | `./mvnw test` |
| Build and test everything, like CI | `./mvnw verify` |
| Start MySQL + API with Docker | `docker compose up -d --build` |
| Stop Docker (keeps the data) | `docker compose down` |
| Also delete the Docker database | `docker compose down -v` |
| Run the API without Docker (needs a running MySQL) | `./mvnw spring-boot:run` |
| Generate a `JWT_SECRET` | `openssl rand -base64 32` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| OpenAPI spec (JSON) | `http://localhost:8080/v3/api-docs` |

Before starting the API: `cp .env.example .env` and fill in the values (see section 9).

---

## 3. Tech stack

| Technology | Version | Used for |
|---|---|---|
| Java | 21 | Language (records, `List.of`, text blocks in tests) |
| Spring Boot | 4.2.0 | Base framework and auto-configuration |
| Spring Web MVC | (Boot) | REST controllers |
| Spring Data JPA + Hibernate | (Boot) | Database access through repositories |
| Spring Security | (Boot) | JWT authentication, roles, CORS |
| Bean Validation | (Boot) | Input validation (`@Valid`, `@NotBlank`…) |
| jjwt | 0.13.0 | Creating and verifying JWTs |
| MySQL | 8.4 | Database for development and Docker |
| H2 | (Boot) | In-memory database for tests |
| springdoc-openapi | 3.3.0 | Swagger UI and OpenAPI spec |
| Lombok | (Boot) | Getters, setters and constructors (`@Data`, `@RequiredArgsConstructor`) |
| JUnit 5, Mockito, MockMvc, AssertJ | (Boot) | Tests |
| Docker / Docker Compose | — | Packaging and running the API with MySQL |
| GitHub Actions | — | CI: tests and Docker image on every push |

In `pom.xml`, `spring-boot-starter-security` excludes its own jjwt version so the explicitly declared version (`jjwt.version` property, 0.13.0) is always used.

---

## 4. Layered architecture

The project follows a classic **layered architecture**. Each layer only talks to the one below it:

```
            Client (Angular, Swagger, curl)
                        │  HTTP + JSON
                        ▼
┌──────────────────────────────────────────────────────┐
│  security/   Spring Security filters                 │  ← runs BEFORE the controllers
│              JwtAuthFilter, SecurityConfig, CORS     │
└──────────────────────────────────────────────────────┘
                        │
                        ▼
┌──────────────────────────────────────────────────────┐
│  controller/ Receives the HTTP request, validates    │
│              the DTO, calls the service, builds the  │
│              response                                │
└──────────────────────────────────────────────────────┘
                        │  DTOs (ProductRequest / ProductResponse)
                        ▼
┌──────────────────────────────────────────────────────┐
│  service/    Business logic. Converts between DTOs   │
│              and entities. Throws exceptions         │
└──────────────────────────────────────────────────────┘
                        │  Entities (Product, User)
                        ▼
┌──────────────────────────────────────────────────────┐
│  repository/ Spring Data JPA interfaces              │
└──────────────────────────────────────────────────────┘
                        │  SQL (Hibernate)
                        ▼
                     MySQL / H2

  Cross-cutting:  exception/ (GlobalExceptionHandler) · config/ (Swagger, initial admin) · dto/
```

**Rules the code follows:**
- Controllers **never** receive or return JPA entities: they use DTOs (records).
- Controllers contain no logic: they validate, delegate to the service and return.
- The service is defined by an **interface** (`ProductService`) and an implementation (`ProductServiceImpl`).
- Errors are thrown as exceptions and turned into HTTP responses in **one place**: `GlobalExceptionHandler`.
- All dependency injection is **constructor-based** with `final` fields (no field `@Autowired`).

---

## 5. Folder structure, file by file

```
InventoryManagerAPI/
├── .github/workflows/ci.yml        CI: tests + Docker image
├── src/main/java/com/arombustamante/inventorymanagerapi/
│   ├── InventoryManagerApiApplication.java
│   ├── config/
│   │   ├── AdminUserInitializer.java
│   │   └── OpenApiConfig.java
│   ├── controller/
│   │   ├── AuthController.java
│   │   └── ProductController.java
│   ├── dto/
│   │   ├── AuthResponse.java
│   │   ├── LoginRequest.java
│   │   ├── ProductRequest.java
│   │   └── ProductResponse.java
│   ├── entity/
│   │   ├── Product.java
│   │   └── User.java
│   ├── exception/
│   │   ├── GlobalExceptionHandler.java
│   │   └── ResourceNotFoundException.java
│   ├── repository/
│   │   ├── ProductRepository.java
│   │   └── UserRepository.java
│   ├── security/
│   │   ├── InvalidTokenException.java
│   │   ├── JwtAuthFilter.java
│   │   ├── SecurityConfig.java
│   │   └── SecurityProblemHandler.java
│   └── service/
│       ├── DatabaseUserDetailsService.java
│       ├── JwtService.java
│       ├── ProductService.java
│       └── ProductServiceImpl.java
├── src/main/resources/application.properties
├── src/test/java/...                (see section 11)
├── src/test/resources/application.properties
├── Dockerfile · docker-compose.yml · .dockerignore
├── .env.example                     variable template (the real .env is ignored by Git)
├── pom.xml · mvnw                   Maven and its wrapper
├── README.md · README.es.md · LICENSE
├── docs/images/                     screenshots used in the README
└── CLAUDE.md                        this file
```

### Package root
- **`InventoryManagerApiApplication`** — entry point (`main`). `@SpringBootApplication` enables auto-configuration and component scanning from this package down.

### `config/` — startup configuration
- **`AdminUserInitializer`** — `ApplicationRunner` that runs on startup. If `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set and that user does not exist, it creates it with the `ADMIN` role and a BCrypt-hashed password. If the variables are empty, it does nothing. **It is the only way to create users** (there is no sign-up endpoint).
- **`OpenApiConfig`** — defines the Swagger documentation:
  - API title, description and version.
  - The `bearerAuth` security scheme (Swagger's **Authorize** button).
  - A shared `ProblemDetail` schema for errors.
  - An `OpenApiCustomizer` that adds to each endpoint the errors it can return: `400` (invalid body or id), `401`, `403` and `404` (when the path has `{id}`). For `/auth/login` it removes the token requirement and documents `400` and `401`.

### `controller/` — web layer
- **`AuthController`** (`/auth`)
  - `POST /auth/login` — receives `LoginRequest` and calls `AuthenticationManager.authenticate()`, which checks the email and password against the database. On success it generates a JWT with `JwtService` and returns `AuthResponse { token }`.
- **`ProductController`** (`/api/products`)

  | Method | Path | Success response | Calls |
  |---|---|---|---|
  | `GET` | `/api/products` | `200` + list | `findAll()` |
  | `GET` | `/api/products/{id}` | `200` + product | `findById(id)` |
  | `POST` | `/api/products` | `201` + product + `Location: /api/products/{id}` header | `create(request)` |
  | `PUT` | `/api/products/{id}` | `200` + product | `update(id, request)` |
  | `DELETE` | `/api/products/{id}` | `204` with no body | `delete(id)` |

  In `create`, `@ResponseStatus(CREATED)` documents the 201 in Swagger and `ResponseEntity.created(...)` adds the `Location` header. In `delete`, `@ResponseStatus(NO_CONTENT)` does both.

### `dto/` — input and output objects (Java records)
- **`LoginRequest(email, password)`** — `@NotBlank @Email` and `@NotBlank`.
- **`AuthResponse(token)`** — login response.
- **`ProductRequest(name, category, stock, price)`** — what the client sends to create or update. **It has no `id`**, so the client cannot change a product's id.
- **`ProductResponse(id, name, category, stock, price)`** — what the API returns. Its static `from(Product)` method converts the entity into the DTO.

### `entity/` — database model (JPA)
- **`Product`** — `product` table. `price` is a `BigDecimal` with `@Column(precision = 12, scale = 2)` → `DECIMAL(12,2)`.
- **`User`** — `user` table: `email`, `password` (BCrypt hash) and `role` (text, for example `"ADMIN"`).

Both use Lombok's `@Data` and an auto-increment `id` (`GenerationType.IDENTITY`).

### `exception/` — centralized error handling
- **`ResourceNotFoundException`** — custom exception; the service throws it when a product does not exist.
- **`GlobalExceptionHandler`** — `@RestControllerAdvice` that turns exceptions into **ProblemDetail** responses (RFC 9457 standard, `Content-Type: application/problem+json`). See the full table in section 7.

### `repository/` — data access
- **`ProductRepository extends JpaRepository<Product, Long>`** — inherits `findAll`, `findById`, `save`, `delete`… without writing SQL.
- **`UserRepository`** — adds `Optional<User> findByEmail(String email)`; Spring Data derives the query from the method name.

### `security/` — authentication and authorization
- **`SecurityConfig`** — configures the Spring Security filter chain (details in section 10):
  - CORS for `http://localhost:4200`.
  - CSRF disabled (no session cookies; the token travels in a header).
  - Access rules by path and role.
  - `STATELESS` sessions.
  - Form login and HTTP Basic disabled.
  - `JwtAuthFilter` before `UsernamePasswordAuthenticationFilter`.
  - `SecurityProblemHandler` for 401 and 403 responses.
  - Beans: `BCryptPasswordEncoder`, `AuthenticationManager`, `CorsConfigurationSource`.
  - A disabled `FilterRegistrationBean` for `JwtAuthFilter` (see section 14).
- **`JwtAuthFilter`** — `OncePerRequestFilter` that runs on every request:
  1. If the path starts with `/auth`, it lets the request through without checking anything.
  2. If there is no `Authorization: Bearer ...` header, it lets the request through unauthenticated. Spring Security then decides whether the path requires login and, if it does, returns 401.
  3. If there is a token, it verifies it with `JwtService`, extracts the email and roles, and stores the authentication in the `SecurityContextHolder`.
  4. If the token is invalid, expired or wrongly signed, it returns 401 "Invalid or expired token" through `SecurityProblemHandler`.
- **`SecurityProblemHandler`** — implements `AuthenticationEntryPoint` (401) and `AccessDeniedHandler` (403). Security errors happen in filters, **before** Spring MVC, so `@RestControllerAdvice` does not see them. This class passes them to the MVC `HandlerExceptionResolver`, so they end up in `GlobalExceptionHandler` with the same format as every other error.
- **`InvalidTokenException`** — `AuthenticationException` subclass that tells "invalid token" apart from "no token" and "wrong password".

### `service/` — business logic
- **`ProductService`** (interface) and **`ProductServiceImpl`**:
  - `findAll()` → all products converted to `ProductResponse`.
  - `findById(id)` → the product, or `ResourceNotFoundException`.
  - `create(request)` → creates a new `Product`, copies the request fields and saves it.
  - `update(id, request)` → finds the product (404 if missing), copies the fields and saves it. **The id always comes from the URL**, never from the body.
  - `delete(id)` → finds the product (404 if missing) and deletes it.
  - `applyRequest(product, request)` (private) → copies name, category, stock and price. Used by `create` and `update`.
- **`JwtService`** — creates and reads tokens:
  - Constructor: decodes `jwt.secret` (Base64) and builds the HMAC key with `Keys.hmacShaKeyFor`. If the key is shorter than 256 bits, startup fails.
  - `generateToken(userDetails)` → token with `sub` = email, a `roles` claim, `iat` and `exp` (now + `jwt.expiration-ms`), signed with HS256.
  - `extractUsername(token)` and `extractRoles(token)` → verify the signature and expiration with `verifyWith(...).parseSignedClaims(...)`. A token without `roles` returns an empty list.
- **`DatabaseUserDetailsService`** — implements Spring Security's `UserDetailsService`. `AuthenticationManager` uses it during login to load the user by email and compare the password with BCrypt.

---

## 6. Information flow

### 6.0 End to end: how a piece of data travels
Example: the administrator saves a product in the frontend.
```
Browser form (Angular)
   │ 1. local validation, then ProductService.createProduct(request)
   ▼
tokenInterceptor ── 2. adds "Authorization: Bearer <JWT>"
   │
   ▼  POST http://localhost:8080/api/products   { name, category, stock, price }
CORS (only http://localhost:4200) ─► JwtAuthFilter ── 3. verifies signature + expiration,
   │                                                     puts (email, roles) in SecurityContext
   ▼
AuthorizationFilter ── 4. does the user have ADMIN?            no ─► 403 ProblemDetail
   ▼
ProductController ── 5. @Valid ProductRequest (JSON → record)  invalid ─► 400 + errors per field
   ▼
ProductServiceImpl.create ── 6. DTO → Product entity
   ▼
ProductRepository.save ── 7. Hibernate INSERT into product; MySQL assigns the id
   ▼
ProductResponse.from(entity) ── 8. entity → DTO
   ▼
201 Created + Location: /api/products/{id} + JSON body
   ▼
Frontend: toast "… was added", back to the list, which reloads GET /api/products
```
Reads follow the same path in reverse: the repository loads entities, the service turns them into `ProductResponse`, and Jackson writes them as JSON (`price` as a number with up to 2 decimals). Any exception on the way becomes a ProblemDetail in `GlobalExceptionHandler` (section 7).

**What crosses each boundary:**
| Boundary | Data |
|---|---|
| Browser ↔ API | JSON: `LoginRequest`, `AuthResponse`, `ProductRequest`, `ProductResponse`, ProblemDetail. The JWT in the `Authorization` header |
| Controller ↔ service | DTO records only |
| Service ↔ repository | JPA entities (`Product`, `User`) |
| Repository ↔ MySQL | SQL generated by Hibernate |
| Inside the JWT | `sub` (email), `roles`, `iat`, `exp`; signed with HS256, **not encrypted** (no secrets inside) |

### 6.1 Login (`POST /auth/login`)
```
Client ──{email, password}──► JwtAuthFilter (path /auth → let through)
                              │
                              ▼
                        AuthController.login()
                              │ @Valid LoginRequest   ── invalid ──► 400 (field errors)
                              ▼
               AuthenticationManager.authenticate()
                              │ uses DatabaseUserDetailsService.loadUserByUsername(email)
                              │ and BCryptPasswordEncoder.matches(password, hash)
                              │                       ── wrong ──► BadCredentialsException → 401
                              ▼
                   JwtService.generateToken(user)
                              ▼
                 200 { "token": "eyJhbGciOi..." }
```
If the email does not exist, Spring Security also reports `BadCredentialsException`, so the API does not reveal which emails are registered.

### 6.2 Authenticated request (for example `GET /api/products/5`)
```
Client ──Authorization: Bearer <token>──► JwtAuthFilter
    │ no token ............................. continues unauthenticated → AuthorizationFilter → 401 "Authentication required"
    │ invalid/expired token ................ 401 "Invalid or expired token"
    │ valid token → SecurityContext = (email, [roles])
    ▼
AuthorizationFilter: does /api/products/** have the ADMIN authority?
    │ no ................................... 403 "You do not have permission to access this resource"
    ▼
ProductController.getById(5) → ProductServiceImpl.findById(5) → ProductRepository.findById(5)
    │ not found ............................ ResourceNotFoundException → 404 "Product not found with id: 5"
    ▼
200 { "id": 5, "name": ..., "price": 9.99 }
```

### 6.3 Create a product (`POST /api/products`)
1. Security works as in 6.2.
2. `@Valid ProductRequest` → on failure, `MethodArgumentNotValidException` → `400` with an `errors` map (field → message).
3. `ProductServiceImpl.create()` builds the entity and saves it; MySQL assigns the `id`.
4. The controller returns `201 Created`, the `Location: http://.../api/products/{id}` header and the product in the body.

### 6.4 Application startup
1. Spring reads `application.properties`, which imports `.env` if it exists (`spring.config.import=optional:file:.env[.properties]`).
2. Hibernate creates or updates the tables (`ddl-auto=update`).
3. `AdminUserInitializer` creates the admin if needed.
4. The server listens on port `8080`.

---

## 7. Error handling

Every error response uses the **ProblemDetail** format:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/products",
  "errors": { "name": "must not be blank", "price": "must not be null" }
}
```

| Situation | Exception | Handled by | Status | `detail` |
|---|---|---|---|---|
| Invalid request body | `MethodArgumentNotValidException` | `GlobalExceptionHandler` | 400 | `Validation failed` + `errors` |
| Malformed JSON or non-numeric id (`/api/products/abc`) | `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException` | `GlobalExceptionHandler` | 400 | `Malformed request` |
| Login with wrong email or password | `BadCredentialsException` | `GlobalExceptionHandler` | 401 | `Invalid email or password` |
| Invalid, expired or wrongly signed token | `InvalidTokenException` | `JwtAuthFilter` → `SecurityProblemHandler` → `GlobalExceptionHandler` | 401 | `Invalid or expired token` |
| Protected path without a token | `InsufficientAuthenticationException` | `SecurityProblemHandler` → `GlobalExceptionHandler` | 401 | `Authentication required` |
| User without the ADMIN role | `AccessDeniedException` | `SecurityProblemHandler` → `GlobalExceptionHandler` | 403 | `You do not have permission to access this resource` |
| Product not found | `ResourceNotFoundException` | `GlobalExceptionHandler` | 404 | `Product not found with id: X` |

When several handlers match an exception, Spring picks the most specific one: for example, `BadCredentialsException` wins over the general `AuthenticationException` handler.

---

## 8. Business rules, validation and data model

### 8.1 Business rules
These are the rules the system guarantees. Each one says where it is enforced.

**Access**
| # | Rule | Where |
|---|---|---|
| A1 | Only authenticated users with the `ADMIN` role can read or change products. There is no public or read-only access to the inventory | `SecurityConfig` |
| A2 | Users cannot sign up. The first admin comes from `ADMIN_EMAIL`/`ADMIN_PASSWORD` on startup, and is created only if that email does not exist yet | `AdminUserInitializer` |
| A3 | A login error never says whether the email exists: always "Invalid email or password" | `GlobalExceptionHandler` |
| A4 | A session lasts `JWT_EXPIRATION_MS` (1 hour by default). After that the user must log in again; there is no refresh token | `JwtService` |
| A5 | The role is read from the token, not from the database, on each request. A role change only applies after the user logs in again | `JwtAuthFilter` |
| A6 | Passwords are only stored as BCrypt hashes | `AdminUserInitializer`, `SecurityConfig` |

**Products**
| # | Rule | Where |
|---|---|---|
| P1 | A product has a name, a category, a stock and a unit price, all required | `ProductRequest` |
| P2 | The name cannot be blank and has at most 100 characters | `ProductRequest` |
| P3 | The category is free text, not blank, at most 50 characters. The API does not keep a list of categories; the frontend offers one | `ProductRequest` |
| P4 | Stock is a whole number of units, 0 or more. 0 means out of stock | `ProductRequest` |
| P5 | The price is 0 or more, with at most 10 integer digits and 2 decimals, stored as `DECIMAL(12,2)` without rounding errors | `ProductRequest`, `Product` |
| P6 | The id is assigned by the database and never comes from the client: `ProductRequest` has no `id`, and `PUT` uses the id of the URL | `ProductServiceImpl` |
| P7 | `PUT` replaces every field of the product (it is not a partial update) | `ProductServiceImpl.applyRequest` |
| P8 | Deleting a product is permanent (no soft delete, no history) | `ProductServiceImpl.delete` |
| P9 | Reading, updating or deleting a missing id answers 404 and changes nothing | `ProductServiceImpl` |
| P10 | Two products may have the same name; there is no uniqueness rule | (none) |
| P11 | The API stores values as received (it does not trim spaces). The frontend trims the name before sending it | frontend `product-form` |

**Derived values** (stock status, stock value, totals by category) are **not** calculated by the API. The frontend calculates them from the product list; see its `CLAUDE.md`.

### 8.2 `ProductRequest` rules
| Field | Type | Rules |
|---|---|---|
| `name` | `String` | required, not blank, at most 100 characters |
| `category` | `String` | required, not blank, at most 50 characters |
| `stock` | `Integer` | required, `>= 0` |
| `price` | `BigDecimal` | required, `>= 0`, at most 10 integer digits and 2 decimals |

### 8.3 Tables
```
product                              user
─────────────────────────            ─────────────────────────
id        BIGINT  PK auto            id        BIGINT  PK auto
name      VARCHAR(255)               email     VARCHAR(255)
category  VARCHAR(255)               password  VARCHAR(255)  (BCrypt hash)
stock     INT                        role      VARCHAR(255)  ("ADMIN")
price     DECIMAL(12,2)
```
The tables have no relationship. Length limits are validated in the DTO, not in the database.

---

## 9. Configuration

### Environment variables (`.env` file, template in `.env.example`)
| Variable | Required | Purpose |
|---|---|---|
| `DB_URL` | no (default `localhost:3306/inventory_db`) | MySQL JDBC URL. In Docker it is set by `docker-compose.yml` |
| `DB_USERNAME` | no (default `root`) | MySQL user |
| `DB_PASSWORD` | **yes** | MySQL password |
| `JWT_SECRET` | **yes** | Base64 key of at least 256 bits used to sign tokens |
| `JWT_EXPIRATION_MS` | no (default 3600000 = 1 hour) | Token lifetime |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | no | Initial admin. **Without them there are no users and nobody can log in** |
| `SHOW_SQL` | no (default `false`) | Prints SQL queries to the console |

### Property files
- `src/main/resources/application.properties` — real configuration. It only contains `${VARIABLE:default}` references; **no secrets are written in it**.
- `src/test/resources/application.properties` — test configuration: in-memory H2 (`MODE=MySQL`, and `NON_KEYWORDS=USER` because `user` is a reserved word in H2), `ddl-auto=create-drop`, a test JWT key and the admin `admin@test.com` / `admin123`.

---

## 10. Security: key decisions

- **Stateless + JWT:** the server stores no sessions. Each request carries its token, so the API can scale to several instances without sharing state.
- **Secure by default:** `anyRequest().authenticated()`. Only `/auth/**`, `/error` and Swagger (`/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**`) are public. Any new endpoint is protected automatically.
- **Roles:** `/api/products/**` requires the `ADMIN` authority. Roles travel inside the token (`roles` claim), so the filter does not query the database on every request.
- **BCrypt passwords:** slow, salted hash; never plain text.
- **Secrets out of the code:** everything comes from environment variables, and `.env` is in `.gitignore`.
- **CORS:** only `http://localhost:4200` (the Angular frontend) is allowed.
- **CSRF disabled:** safe because authentication does not use cookies; the browser never sends the token automatically.
- **Generic login errors:** the same "Invalid email or password" for an unknown email and for a wrong password.

---

## 11. Tests (32 in total)

`./mvnw test` — they use in-memory H2, so neither MySQL nor Docker is needed.

| Class | Type | Count | What it checks |
|---|---|---|---|
| `service/ProductServiceImplTest` | Unit (Mockito) | 8 | Service CRUD; 404 when missing; `update` keeps the URL id; nothing is saved or deleted when the product is missing |
| `service/JwtServiceTest` | Unit | 5 | Valid token with email and roles; rejects tokens signed with another key, expired or malformed; a token without roles returns an empty list |
| `controller/ProductControllerTest` | `@WebMvcTest` + MockMvc | 13 | 401 without a token and with an invalid token, 403 without the ADMIN role (with ProblemDetail body); 200, 201 with `Location`, 204; 400 for validation, a price with 3 decimals, malformed JSON and a non-numeric id; 404 |
| `controller/AuthControllerTest` | `@WebMvcTest` + MockMvc | 3 | Successful login returns the token; wrong password gives 401; invalid email gives 400 |
| `InventoryManagerApiApplicationTests` | Integration (`@SpringBootTest`) | 3 | Starts the whole app: real login with the initial admin and full create → update → read → delete → 404 cycle; failed login gives 401; Swagger is public and documents success and error codes |

The `@WebMvcTest` classes import `SecurityConfig`, `JwtAuthFilter` and `SecurityProblemHandler` to test the real security rules. `JwtService` and the services are replaced with mocks (`@MockitoBean`).

---

## 12. Docker and CI

- **`Dockerfile`** (multi-stage):
  1. `build` stage with JDK 21: downloads dependencies first, to take advantage of the layer cache, then builds the jar.
  2. Final stage with only JRE 21 and the jar, run as an unprivileged user (`spring`). The image is smaller and safer.
- **`docker-compose.yml`:**
  - `db` service: MySQL 8.4 with the `mysql-data` volume and a healthcheck.
  - `api` service: built from the Dockerfile; waits until the database is healthy (`condition: service_healthy`).
  - Reads variables from `.env`, and fails with a clear message if `DB_PASSWORD` or `JWT_SECRET` is missing.
  - Only publishes the API's port 8080; MySQL is not exposed to the host.
- **`.github/workflows/ci.yml`:** on every push to `main` and every pull request.
  1. `test` job: `./mvnw -B verify` with Java 21. `actions/cache` keeps `~/.m2/repository` (keyed on `pom.xml`, with `restore-keys`, so a pom change only downloads the new artifacts) and `~/.m2/wrapper` (keyed on the wrapper properties).
  2. `docker` job (only if the tests pass): builds the image with Buildx (`docker/build-push-action`, no push) and the GitHub Actions layer cache (`type=gha`). While `pom.xml` does not change, the dependency layer is reused and the build does not contact Maven Central.
  - Why the caches: Maven Central occasionally fails to serve a file to GitHub runners, and both CI failures in December 2026 were that. Fewer downloads means fewer chances to hit it.

---

## 13. Project conventions

- **Commits:** in English, following Conventional Commits (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `build:`, `ci:`, `chore:`). One commit per topic.
- **Work on a branch**, run `./mvnw verify`, then merge it into `main` locally with `git merge --no-ff` and push. No pull requests: it is a one-person project. Check that CI passes on `main` after the push.
- **Packages** in lowercase; **names** in English (code, error messages and logs).
- **Constructor injection**: `private final` + `@RequiredArgsConstructor`. When `@Value` or `@Qualifier` is needed, write the constructor by hand (see `AdminUserInitializer` and `SecurityProblemHandler`).
- **DTOs as records**, with a static `from(entity)` method for conversion.
- **Errors:** throw an exception and handle it in `GlobalExceptionHandler`; never build error responses in a controller.
- **Every behavior change comes with a test.** Run `./mvnw test` before each commit.
- Documentation exists in English (`README.md`) and Spanish (`README.es.md`): update both.
- Never put secrets in code or in `application.properties`; use environment variables and document them in `.env.example` and both READMEs.

---

## 14. Non-obvious details (gotchas)

- **Disabled `FilterRegistrationBean`:** `JwtAuthFilter` is a `@Component`, and Spring Boot automatically registers every `Filter` bean as a servlet filter. Without the `FilterRegistrationBean` with `setEnabled(false)`, it would run **twice**: once outside Spring Security and once inside it.
- **`@RestControllerAdvice` does not see filter errors**; that is why `SecurityProblemHandler` exists (section 5).
- **`ddl-auto=update` does not change the type of an existing column.** When `price` moved from `Double` to `BigDecimal`, databases created earlier kept `DOUBLE` and needed an `ALTER TABLE`. A more serious project should use Flyway.
- **H2 and the `user` table:** `user` is a reserved word in H2, so the tests use `NON_KEYWORDS=USER`.
- **Swagger and `ResponseEntity`:** springdoc does not read the status code from a `ResponseEntity`, so it must be declared with `@ResponseStatus` for the docs to show 201 or 204.
- **`Location` header:** built with `fromCurrentRequestUri()` instead of `fromCurrentRequest()`, because the latter would copy the URL's query parameters.

---

## 15. Common interview questions, short answers

- **Why DTOs instead of returning the entity?** To separate the API contract from the database model, avoid exposing internal fields, and stop the client from changing fields like `id`.
- **Why an interface for the service?** It allows swapping the implementation and mocking it in controller tests, and the controller depends on a contract rather than a concrete class.
- **Why constructor injection?** Dependencies are `final` (immutable), they are required to build the object, and they can be passed by hand in unit tests without Spring.
- **How does JWT work here?** Login generates an HS256 token with the email, roles and expiration. On each request, `JwtAuthFilter` verifies the signature and expiration and loads the authentication into the `SecurityContext`. Nothing is stored on the server.
- **What happens when the token expires?** jjwt throws `ExpiredJwtException`; the filter returns 401 "Invalid or expired token" and the client has to log in again.
- **Why `BigDecimal` for the price?** `double` cannot represent most decimals exactly (0.1 + 0.2 ≠ 0.3); with money that causes rounding errors.
- **Why 201 and 204?** That is the HTTP semantics: 201 means a resource was created (and `Location` says where); 204 means success with no content.
- **Why ProblemDetail?** It is a standard (RFC 9457) for HTTP errors. The client always gets the same structure and can show `detail` or the per-field `errors`.
- **Why H2 in tests and MySQL in production?** Tests run fast and without external dependencies, including in CI. The trade-off is that H2 is not identical to MySQL; Testcontainers would solve that.
- **What would you improve?** Flyway migrations, pagination and filters, a read-only `USER` role, entity constraints (`nullable`, unique email), Testcontainers, refresh tokens and an AWS deployment.

---

## 16. Known limitations

- There is no sign-up endpoint: users are created by `AdminUserInitializer` or directly in the database.
- Only the `ADMIN` role exists; every product endpoint requires it.
- `GET /api/products` returns every product, with no pagination.
- The CORS origin (`http://localhost:4200`) is hard-coded in `SecurityConfig`; deploying would require moving it to an environment variable.
- The database schema is managed by Hibernate (`ddl-auto=update`), without versioned migrations.
