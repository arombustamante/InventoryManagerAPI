# Inventory Manager API

[English](README.md) | **Español**

[![CI](https://github.com/arombustamante/InventoryManagerAPI/actions/workflows/ci.yml/badge.svg)](https://github.com/arombustamante/InventoryManagerAPI/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-brightgreen)
![MySQL](https://img.shields.io/badge/MySQL-8-blue)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

API REST para gestionar un inventario de productos (nombre, categoría, stock y precio), protegida con autenticación JWT y acceso por roles.
Es el backend de [inventory-manager-frontend](https://github.com/arombustamante/inventory-manager-frontend) (Angular).

> JWT認証付きの在庫管理REST API（Java / Spring Boot）

## Sobre el proyecto

**El problema.** Muchos negocios pequeños (tiendas, minimarkets, almacenes) llevan su stock en una hoja de cálculo o en papel. Los datos están en un solo sitio, cualquiera puede cambiarlos y nada evita errores como stock negativo, precios con tres decimales o nombres vacíos.

**La solución.** Este API guarda el inventario en una base de datos y lo convierte en la única fuente de verdad:

- **Acceso controlado:** solo administradores autenticados pueden leer o cambiar productos.
- **Datos siempre válidos:** cada escritura se valida, y los precios se guardan como decimales exactos, sin errores de redondeo.
- **Errores predecibles:** todo fallo responde con el mismo formato JSON, así cualquier cliente puede mostrar un mensaje claro.

**Para quién es.** Un administrador que gestiona los productos desde el [frontend en Angular](https://github.com/arombustamante/inventory-manager-frontend), y desarrolladores que exploran el API en Swagger UI.

**Cómo encaja en el sistema.** El frontend llama a este API; el API valida cada petición y guarda los datos en MySQL. Los totales, el estado del stock y los gráficos se calculan en el frontend.

```mermaid
flowchart LR
    Admin(["Administrador"]) --> FE["inventory-manager-frontend<br/>Angular · :4200"]
    FE -->|"HTTP + JSON<br/>Bearer JWT"| API["InventoryManagerAPI<br/>Spring Boot · :8080"]
    API --> DB[("MySQL 8")]
    Dev(["Desarrollador"]) -->|"Swagger UI / curl"| API
```

**Reglas de negocio principales**

- Solo los usuarios con rol `ADMIN` acceden a los productos, y entran con email y contraseña. La sesión dura 1 hora (configurable).
- No hay registro: el primer admin se crea al arrancar a partir de variables de entorno.
- Un producto necesita nombre (hasta 100 caracteres), categoría (hasta 50), un stock entero de 0 o más y un precio de 0 o más con como máximo 2 decimales.
- El id del producto siempre lo asigna la base de datos; el cliente nunca puede definirlo ni cambiarlo.
- Borrar un producto es definitivo.

## Inicio rápido

```bash
git clone https://github.com/arombustamante/InventoryManagerAPI.git
cd InventoryManagerAPI && cp .env.example .env   # luego define JWT_SECRET y la contraseña del admin
docker compose up --build                        # Swagger UI: http://localhost:8080/swagger-ui.html
```

Más detalles en [Cómo levantar el proyecto](#cómo-levantar-el-proyecto).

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

## Arquitectura

```mermaid
flowchart LR
    Client["Cliente<br/>(Angular / Swagger / curl)"] -->|HTTP + JWT| Filter["JwtAuthFilter"]
    Filter --> Controller["Controladores<br/>(REST + DTOs)"]
    Controller --> Service["Servicios<br/>(reglas de negocio)"]
    Service --> Repository["Repositorios<br/>Spring Data JPA"]
    Repository --> DB[("MySQL 8")]
    Controller -.->|errores| Handler["GlobalExceptionHandler<br/>(RFC 7807)"]
```

## Decisiones de diseño

- **DTOs en lugar de exponer entidades.** Las peticiones y respuestas usan DTOs dedicados, así que el contrato del API es independiente del modelo de base de datos, y los campos internos (como IDs o datos de auditoría) no se pueden sobrescribir desde el cuerpo de una petición.
- **Seguro por defecto.** Todo endpoint requiere autenticación salvo que se marque explícitamente como público. Agregar un controlador nuevo no puede crear un endpoint abierto por accidente.
- **Autenticación JWT sin estado.** No hay sesiones en el servidor: cada petición lleva un token firmado, lo que hace que el API sea simple de escalar y fácil de consumir desde una SPA.
- **Formato de error estándar (RFC 7807).** Todos los errores se devuelven como respuestas `ProblemDetail` con campos consistentes y códigos de estado correctos (400, 401, 403, 404), para que los clientes puedan manejarlos en un solo lugar.
- **Configuración mediante variables de entorno.** Las credenciales de la base de datos y el secreto JWT nunca se suben al repositorio; `.env.example` documenta lo que se necesita.
- **Pruebas rápidas y aisladas.** Las pruebas corren sobre una base de datos H2 en memoria, así que no dependen de un MySQL local y se ejecutan igual en CI.

## Lo que aprendí

- Cómo funciona la cadena de filtros de Spring Security y dónde conectar un filtro JWT propio.
- A separar la validación (Bean Validation en los DTOs) de las reglas de negocio (en los servicios).
- A escribir pruebas unitarias con Mockito y pruebas de controladores con MockMvc.
- A empaquetar la app y su base de datos con Docker Compose para que cualquiera pueda levantarla con un solo comando.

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
