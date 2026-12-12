# Inventory Manager API

[English](README.md) | **Español**

[![CI](https://github.com/arombustamante/InventoryManagerAPI/actions/workflows/ci.yml/badge.svg)](https://github.com/arombustamante/InventoryManagerAPI/actions/workflows/ci.yml)

API REST para gestionar un inventario de productos (nombre, categoría, stock y precio), protegida con autenticación JWT y acceso por roles.
Es el backend de [inventory-manager-frontend](https://github.com/arombustamante/inventory-manager-frontend) (Angular).

## Tecnologías

- Java 21, Spring Boot 4
- Spring Security con autenticación JWT sin sesión (jjwt 0.12) y contraseñas cifradas con BCrypt
- Spring Data JPA + MySQL 8
- Bean Validation y respuestas de error RFC 7807 (`ProblemDetail`)
- OpenAPI / Swagger UI (springdoc)
- JUnit 5, Mockito, MockMvc y H2 para las pruebas
- Docker y Docker Compose

## Funcionalidades

- Endpoint de login que devuelve un JWT firmado
- CRUD de productos restringido a usuarios con rol `ADMIN`
- Validación de datos con mensajes de error claros por campo
- Respuestas de error consistentes: `400` datos inválidos, `401` token ausente o inválido, `403` rol incorrecto, `404` no encontrado
- Seguro por defecto: todo endpoint requiere autenticación salvo que se declare público
- Secretos cargados desde variables de entorno, nunca escritos en el código
- Usuario administrador inicial creado al arrancar a partir de variables de entorno

## Estructura del proyecto

```
src/main/java/com/arombustamante/inventorymanagerapi
├── config       # Configuración de Swagger y usuario admin inicial
├── controller   # Endpoints REST
├── dto          # Objetos de entrada y salida
├── entity       # Entidades JPA
├── exception    # Excepciones propias y manejador global de errores
├── repository   # Repositorios de Spring Data
├── security     # Configuración de seguridad y filtro JWT
└── service      # Lógica de negocio, manejo de JWT y carga de usuarios
```

## Cómo levantar el proyecto

### 1. Configurar las variables de entorno

```bash
cp .env.example .env
```

Edita `.env` y pon tus propios valores:

| Variable | Descripción |
|---|---|
| `DB_URL` | URL JDBC de la base de datos MySQL (solo se usa sin Docker) |
| `DB_USERNAME` | Usuario de la base de datos |
| `DB_PASSWORD` | Contraseña de la base de datos |
| `JWT_SECRET` | Clave Base64 de al menos 256 bits. Genera una con `openssl rand -base64 32` |
| `JWT_EXPIRATION_MS` | Duración del token en milisegundos (por defecto 1 hora) |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Primer usuario administrador, se crea al arrancar si no existe |
| `SHOW_SQL` | Ponlo en `true` para ver las consultas SQL (por defecto `false`) |

`.env` está en el `.gitignore`, así que tus secretos se quedan en tu computadora.

### 2a. Con Docker (recomendado)

Solo necesitas Docker.

```bash
docker compose up --build
```

Esto levanta MySQL y la API. La API queda disponible en `http://localhost:8080`.

### 2b. En local

Necesitas Java 21 y un servidor MySQL en ejecución.

```bash
./mvnw spring-boot:run
```

### 3. Probarlo

Abre Swagger UI en **http://localhost:8080/swagger-ui.html**, llama a `POST /auth/login`, copia el token y pulsa **Authorize**.

![Swagger UI con los endpoints del API](docs/images/swagger-ui.png)

O con curl:

```bash
# Iniciar sesión y guardar el token
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@example.com","password":"change-me"}' | jq -r .token)

# Crear un producto
curl -X POST http://localhost:8080/api/products \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Hammer","category":"Tools","stock":5,"price":9.99}'
```

## Endpoints

| Método | Endpoint | Descripción | Éxito | Acceso |
|---|---|---|---|---|
| `POST` | `/auth/login` | Iniciar sesión y recibir un JWT | `200` | Público |
| `GET` | `/api/products` | Listar todos los productos | `200` | ADMIN |
| `GET` | `/api/products/{id}` | Obtener un producto | `200` | ADMIN |
| `POST` | `/api/products` | Crear un producto | `201` + cabecera `Location` | ADMIN |
| `PUT` | `/api/products/{id}` | Actualizar un producto | `200` | ADMIN |
| `DELETE` | `/api/products/{id}` | Eliminar un producto | `204` | ADMIN |

Los endpoints protegidos necesitan el header `Authorization: Bearer <token>`.

Ejemplo de respuesta de error (`400 Bad Request`):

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

## Pruebas

```bash
./mvnw test
```

Las pruebas usan una base de datos H2 en memoria, así que no necesitan MySQL. Incluyen:

- **Pruebas unitarias** del servicio de productos y del servicio JWT (tokens válidos, expirados, alterados y mal formados)
- **Pruebas de controladores** con MockMvc que cubren las reglas de seguridad (401 / 403), errores de validación y respuestas 404
- **Prueba de integración** que levanta toda la aplicación, inicia sesión y recorre el ciclo completo de un producto

GitHub Actions corre las pruebas y construye la imagen Docker en cada push y pull request.

## Licencia

[MIT](LICENSE)

## Autor

**Arom Bustamante** · [GitHub](https://github.com/arombustamante)
