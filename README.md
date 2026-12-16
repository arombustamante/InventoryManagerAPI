# Inventory Manager API

**English** | [Español](README.es.md)

[![CI](https://github.com/arombustamante/InventoryManagerAPI/actions/workflows/ci.yml/badge.svg)](https://github.com/arombustamante/InventoryManagerAPI/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-brightgreen)
![MySQL](https://img.shields.io/badge/MySQL-8-blue)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

REST API for managing a product inventory (name, category, stock and price), secured with JWT authentication and role-based access.
It is the backend of [inventory-manager-frontend](https://github.com/arombustamante/inventory-manager-frontend) (Angular).

> JWT認証付きの在庫管理REST API（Java / Spring Boot）

## About the project

**The problem.** Many small businesses (shops, minimarkets, small warehouses) track their stock in a spreadsheet or on paper. The data lives in one place, anyone can change it, and nothing stops mistakes such as negative stock, prices with three decimals or empty names.

**The solution.** This API keeps the inventory in a database and makes it the single source of truth:

- **Controlled access:** only authenticated administrators can read or change products.
- **Always-valid data:** every write is validated, and prices are stored as exact decimals, without rounding errors.
- **Predictable errors:** every failure answers with the same JSON format, so any client can show a clear message.

**Who it is for.** An administrator who manages the products from the [Angular frontend](https://github.com/arombustamante/inventory-manager-frontend), and developers who explore the API in Swagger UI.

**How it fits in the system.** The frontend calls this API; the API validates every request and stores the data in MySQL. Totals, stock status and charts are calculated in the frontend.

```mermaid
flowchart LR
    Admin(["Administrator"]) --> FE["inventory-manager-frontend<br/>Angular · :4200"]
    FE -->|"HTTP + JSON<br/>Bearer JWT"| API["InventoryManagerAPI<br/>Spring Boot · :8080"]
    API --> DB[("MySQL 8")]
    Dev(["Developer"]) -->|"Swagger UI / curl"| API
```

**Main business rules**

- Only users with the `ADMIN` role can access the products, and they log in with email and password. Sessions last 1 hour (configurable).
- There is no sign-up: the first admin is created on startup from environment variables.
- A product needs a name (up to 100 characters), a category (up to 50), a whole stock of 0 or more and a price of 0 or more with at most 2 decimals.
- The product id is always assigned by the database; clients can never set or change it.
- Deleting a product is permanent.

## Quick start

```bash
git clone https://github.com/arombustamante/InventoryManagerAPI.git
cd InventoryManagerAPI && cp .env.example .env   # then set JWT_SECRET and the admin password
docker compose up --build                        # Swagger UI: http://localhost:8080/swagger-ui.html
```

See [Getting started](#getting-started) for details.

## Tech stack

- Java 21, Spring Boot 4
- Spring Security with stateless JWT authentication (jjwt 0.12) and BCrypt password hashing
- Spring Data JPA + MySQL 8
- Bean Validation and RFC 7807 error responses (`ProblemDetail`)
- OpenAPI / Swagger UI (springdoc)
- JUnit 5, Mockito, MockMvc and H2 for tests
- Docker and Docker Compose

## Features

- Login endpoint that returns a signed JWT
- Product CRUD restricted to users with the `ADMIN` role
- Request validation with clear field-level error messages
- Consistent error responses: `400` invalid input, `401` missing or invalid token, `403` wrong role, `404` not found
- Secure by default: every endpoint requires authentication unless it is explicitly public
- Secrets loaded from environment variables, never stored in the code
- Initial admin user created on startup from environment variables

## Architecture

```mermaid
flowchart LR
    Client["Client<br/>(Angular / Swagger / curl)"] -->|HTTP + JWT| Filter["JwtAuthFilter"]
    Filter --> Controller["Controllers<br/>(REST + DTOs)"]
    Controller --> Service["Services<br/>(business rules)"]
    Service --> Repository["Spring Data JPA<br/>Repositories"]
    Repository --> DB[("MySQL 8")]
    Controller -.->|errors| Handler["GlobalExceptionHandler<br/>(RFC 7807)"]
```

## Design decisions

- **DTOs instead of exposing entities.** Requests and responses use dedicated DTOs, so the API contract is independent from the database model, and internal fields (like IDs or audit data) can't be overwritten from a request body.
- **Secure by default.** Every endpoint requires authentication unless it is explicitly marked as public. Adding a new controller can't accidentally create an open endpoint.
- **Stateless JWT authentication.** No server-side sessions: each request carries a signed token, which keeps the API simple to scale and easy to consume from a SPA.
- **Standard error format (RFC 7807).** All errors are returned as `ProblemDetail` responses with consistent fields and correct status codes (400, 401, 403, 404), so clients can handle them in one place.
- **Configuration through environment variables.** Database credentials and the JWT secret are never committed; `.env.example` documents what is needed.
- **Fast, isolated tests.** Tests run against an in-memory H2 database, so they don't depend on a local MySQL and run the same way in CI.

## What I learned

- How Spring Security's filter chain works and where to plug in a custom JWT filter.
- Separating validation (Bean Validation on DTOs) from business rules (in services).
- Writing unit tests with Mockito and controller tests with MockMvc.
- Packaging the app and its database with Docker Compose so anyone can run it with one command.

## Project structure

```
src/main/java/com/arombustamante/inventorymanagerapi
├── config       # Swagger configuration and initial admin user
├── controller   # REST endpoints
├── dto          # Request and response objects
├── entity       # JPA entities
├── exception    # Custom exceptions and global error handler
├── repository   # Spring Data repositories
├── security     # Security configuration and JWT filter
└── service      # Business logic, JWT handling and user loading
```

## Getting started

### 1. Configure environment variables

```bash
cp .env.example .env
```

Edit `.env` and set your own values:

| Variable | Description |
|---|---|
| `DB_URL` | JDBC URL of the MySQL database (only used when running without Docker) |
| `DB_USERNAME` | Database user |
| `DB_PASSWORD` | Database password |
| `JWT_SECRET` | Base64 key of at least 256 bits. Generate one with `openssl rand -base64 32` |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds (default 1 hour) |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | First admin user, created on startup if it does not exist |
| `SHOW_SQL` | Set to `true` to print SQL queries (default `false`) |

`.env` is ignored by Git, so your secrets stay on your machine.

### 2a. Run with Docker (recommended)

Requires Docker only.

```bash
docker compose up --build
```

This starts MySQL and the API. The API is available at `http://localhost:8080`.

### 2b. Run locally

Requires Java 21 and a running MySQL server.

```bash
./mvnw spring-boot:run
```

### 3. Try it

Open Swagger UI at **http://localhost:8080/swagger-ui.html**, call `POST /auth/login`, copy the token and click **Authorize**.

![Swagger UI with the API endpoints](docs/images/swagger-ui.png)

Or with curl:

```bash
# Log in and save the token
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@example.com","password":"change-me"}' | jq -r .token)

# Create a product
curl -X POST http://localhost:8080/api/products \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Hammer","category":"Tools","stock":5,"price":9.99}'
```

## API endpoints

| Method | Endpoint | Description | Success | Access |
|---|---|---|---|---|
| `POST` | `/auth/login` | Log in and receive a JWT | `200` | Public |
| `GET` | `/api/products` | List all products | `200` | ADMIN |
| `GET` | `/api/products/{id}` | Get one product | `200` | ADMIN |
| `POST` | `/api/products` | Create a product | `201` + `Location` header | ADMIN |
| `PUT` | `/api/products/{id}` | Update a product | `200` | ADMIN |
| `DELETE` | `/api/products/{id}` | Delete a product | `204` | ADMIN |

Protected endpoints need the header `Authorization: Bearer <token>`.

Example error response (`400 Bad Request`):

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "errors": {
    "name": "must not be blank",
    "price": "must not be null"
  }
}
```

## Tests

```bash
./mvnw test
```

Tests use an in-memory H2 database, so MySQL is not required. They include:

- **Unit tests** for the product service and the JWT service (valid, expired, tampered and malformed tokens)
- **Controller tests** with MockMvc covering security rules (401 / 403), validation errors and 404 responses
- **Integration test** that starts the whole application, logs in and runs the full product lifecycle

GitHub Actions runs the tests and builds the Docker image on every push and pull request.

## License

[MIT](LICENSE)

## Author

**Arom Bustamante** · [GitHub](https://github.com/arombustamante)
