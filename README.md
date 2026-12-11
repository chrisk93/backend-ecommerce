# Ecommerce API — Spring Boot

Servicio REST de e-commerce para gestionar **usuarios, productos, inventario y órdenes de compra**,
con **reportes** (productos activos, más vendidos y clientes frecuentes) y **búsqueda de productos**.

Construido con Spring Boot 4 y Java 17 sobre una base de datos H2 en memoria que se crea y se carga
con datos de ejemplo en cada arranque, por lo que no requiere instalar ninguna base de datos.

---

## Tabla de contenido

1. [Funcionalidades](#funcionalidades)
2. [Tecnologías](#tecnologías)
3. [Requisitos previos](#requisitos-previos)
4. [Cómo correr en local](#cómo-correr-en-local)
5. [Cómo correr las pruebas](#cómo-correr-las-pruebas)
6. [Arquitectura](#arquitectura)
7. [Organización de carpetas](#organización-de-carpetas)
8. [Modelo de datos](#modelo-de-datos)
9. [Datos iniciales](#datos-iniciales)
10. [API REST](#api-rest)
11. [Reglas de negocio](#reglas-de-negocio)
12. [Manejo de errores](#manejo-de-errores)
13. [Decisiones técnicas](#decisiones-técnicas)
14. [Estrategia de pruebas](#estrategia-de-pruebas)

---

## Funcionalidades

| Requisito | Descripción |
|---|---|
| **Productos** | El borrado es lógico (`active = false`); un producto inactivo se oculta sin perder su historial. Ajuste de inventario por endpoint dedicado. |
| **Órdenes** | con ciclo de vida `PENDING → PAID → SHIPPED` y cancelación. Cada operación descuenta o repone stock. |
| **Detalle de orden** | Tabla intermedia entre órdenes y productos. Se gestiona a través de la orden. |
| **Usuarios** |La contraseña se guarda cifrada con BCrypt y nunca se devuelve en las respuestas. |
| **Reportes** | Productos activos, top N de productos más vendidos y top N de clientes frecuentes (5 por defecto). |
| **Búsqueda** | Búsqueda de productos por id o por nombre (coincidencia parcial y sin distinguir mayúsculas), paginada. |

---

## Tecnologías

| Tecnología | Versión | Uso |
|---|---|---|
| Java | 17 | Lenguaje |
| Spring Boot | 4.2.0 | Framework base |
| Spring Web MVC | 7.1 | API REST |
| Spring Data JPA / Hibernate ORM | 4.2 / 7.4 | Persistencia |
| H2 Database | 2.5 | Base de datos en memoria |
| Hibernate Validator (Jakarta Validation) | 9.1 | Validación de las peticiones |
| Spring Security Crypto | 7.2 | Solo `BCryptPasswordEncoder` para las contraseñas (sin Spring Security completo) |
| Lombok | — | Reducción de código repetitivo en las entidades |
| Maven (wrapper incluido) | 3.x | Build y dependencias |
| JUnit 5, Mockito, AssertJ, MockMvc | — | Pruebas |

---

## Requisitos previos

- **JDK 17** o superior en el `PATH` (`java -version`).
- No hace falta instalar Maven: el proyecto incluye el wrapper (`./mvnw` en macOS/Linux, `mvnw.cmd` en Windows).
- Puerto **8080** libre.

---

## Cómo correr en local

Todos los comandos se ejecutan desde la raíz del proyecto (donde está `pom.xml`).

### Opción 1: con Maven (desarrollo)

```bash
./mvnw spring-boot:run
```

### Opción 2: empaquetar y ejecutar el jar

```bash
./mvnw clean package
java -jar target/thomas-0.0.1-SNAPSHOT.jar
```

`clean package` compila, ejecuta todas las pruebas y genera el jar. Para empaquetar sin pruebas:

```bash
./mvnw clean package -DskipTests
```

En Windows, reemplaza `./mvnw` por `mvnw.cmd`.

### Verificar que está arriba

La aplicación queda en `http://localhost:8080`. En el log debe aparecer
`Started ThomasApplication in ... seconds`.

```bash
curl http://localhost:8080/api/products
curl http://localhost:8080/api/reports/top-products
```

### Consola de la base de datos (H2)

- URL: `http://localhost:8080/h2-console`
- JDBC URL: `jdbc:h2:mem:ecommerce`
- Usuario: `sa`
- Contraseña: *(vacía)*

> La base vive en memoria: se recrea con `schema.sql` y `data.sql` en cada arranque y los cambios se
> pierden al detener la aplicación.

### Configuración

`src/main/resources/application.properties`:

| Propiedad | Valor | Motivo |
|---|---|---|
| `spring.datasource.url` | `jdbc:h2:mem:ecommerce;DB_CLOSE_DELAY=-1` | Base en memoria que vive mientras la app esté arriba |
| `spring.jpa.hibernate.ddl-auto` | `none` | El esquema lo define `schema.sql`, no Hibernate |
| `spring.sql.init.mode` | `always` | Ejecuta `schema.sql` y `data.sql` al arrancar |
| `spring.jpa.open-in-view` | `false` | Las consultas ocurren solo dentro de los servicios |
| `spring.h2.console.enabled` | `true` | Consola web de H2 en `/h2-console` |

Para usar otro puerto: `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=9090`
o `java -jar target/thomas-0.0.1-SNAPSHOT.jar --server.port=9090`.

---

## Cómo correr las pruebas

```bash
# Todas las pruebas
./mvnw test

# Una clase
./mvnw test -Dtest=OrderServiceUpdateTest

# Un método
./mvnw test -Dtest=OrderServiceUpdateTest#updateCountsTheStockReleasedByTheOrderAsAvailable

# Varias clases o un patrón
./mvnw test -Dtest='Order*Test'

# Build completo: compila, prueba y empaqueta
./mvnw clean package
```

Los reportes de cada ejecución quedan en `target/surefire-reports/`.

> En la salida aparece una línea `ERROR ... Unexpected error on /test/unexpected`. Es esperada: la
> genera a propósito la prueba que verifica que un error inesperado responde 500 sin exponer detalles.

---

## Arquitectura

Aplicación monolítica en **capas**, organizada **por funcionalidad** (package-by-feature): cada
módulo de negocio (`user`, `product`, `order`, `report`) contiene su controlador, servicio,
repositorio, entidades y DTOs. Lo transversal vive en `common`.

```
          HTTP (JSON)
               │
┌──────────────▼───────────────┐
│  Controller  (@RestController) │  Rutas, códigos HTTP, validación de entrada (@Valid)
└──────────────┬───────────────┘
               │ DTOs (records)
┌──────────────▼───────────────┐
│  Service     (@Service)        │  Reglas de negocio y transacciones (@Transactional)
└──────────────┬───────────────┘
               │ Entidades JPA
┌──────────────▼───────────────┐
│  Repository  (Spring Data JPA) │  Consultas, bloqueos, proyecciones
└──────────────┬───────────────┘
               │
          H2 (en memoria)

  GlobalExceptionHandler (@RestControllerAdvice): traduce excepciones a respuestas
```

**Principios aplicados:**

- **Los controladores no contienen lógica:** reciben y validan el DTO, llaman al servicio y fijan el
  código HTTP (`201` + `Location` al crear, `204` al eliminar).
- **Los servicios son la frontera transaccional:** `@Transactional(readOnly = true)` a nivel de clase
  y `@Transactional` en las operaciones de escritura. Si una regla falla, la transacción se revierte
  y no queda ningún cambio a medias.
- **Las entidades nunca salen de la capa de servicio:** la API expone *records* de Java
  (`XxxRequest` / `XxxResponse`) con un método estático `from(entidad)`. Así la contraseña del
  usuario nunca se serializa y el contrato de la API no depende del modelo JPA.
- **Errores como excepciones de dominio:** los servicios lanzan excepciones con significado
  (`ResourceNotFoundException`, `ConflictException`, …) y un único manejador global las convierte en
  respuestas `application/problem+json`.

---

## Organización de carpetas

```
thomas/
├── pom.xml                         Dependencias y build
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
└── src/
    ├── main/
    │   ├── java/com/prueba/thomas/
    │   │   ├── ThomasApplication.java          Punto de entrada
    │   │   ├── common/
    │   │   │   ├── config/PasswordConfig.java  Bean BCryptPasswordEncoder
    │   │   │   ├── dto/PageResponse.java       Envoltorio de respuestas paginadas
    │   │   │   └── exception/                  Excepciones de dominio y GlobalExceptionHandler
    │   │   ├── user/
    │   │   │   ├── User.java                   Entidad (tabla users)
    │   │   │   ├── UserRepository.java
    │   │   │   ├── UserService.java
    │   │   │   ├── UserController.java         /api/users
    │   │   │   └── dto/                        UserRequest, UserResponse
    │   │   ├── product/
    │   │   │   ├── Product.java                Entidad (tabla products)
    │   │   │   ├── ProductRepository.java      Incluye lectura con bloqueo pesimista
    │   │   │   ├── ProductSpecifications.java  Filtros dinámicos (id, nombre, activo)
    │   │   │   ├── ProductService.java
    │   │   │   ├── ProductController.java      /api/products
    │   │   │   └── dto/                        ProductRequest, ProductResponse, StockRequest
    │   │   ├── order/
    │   │   │   ├── Order.java                  Entidad (tabla orders)
    │   │   │   ├── OrderDetail.java            Entidad (tabla detail_order)
    │   │   │   ├── OrderState.java             Estados y transiciones permitidas
    │   │   │   ├── OrderRepository.java        CRUD, listado filtrado y consultas de reportes
    │   │   │   ├── OrderService.java           Reglas de órdenes e inventario
    │   │   │   ├── OrderController.java        /api/orders
    │   │   │   └── dto/                        OrderRequest, OrderItemRequest, StateRequest,
    │   │   │                                   OrderResponse, OrderDetailResponse
    │   │   └── report/
    │   │       ├── ReportService.java
    │   │       ├── ReportController.java       /api/reports
    │   │       └── dto/                        TopProductResponse, TopCustomerResponse
    │   └── resources/
    │       ├── application.properties
    │       ├── schema.sql                      DDL: tablas, llaves, CHECKs e índices
    │       └── data.sql                        Datos iniciales
    └── test/java/com/prueba/thomas/            Misma estructura por módulo (ver Estrategia de pruebas)
```

---

## Modelo de datos

```
┌──────────────┐ 1      N ┌──────────────┐ 1      N ┌────────────────┐ N      1 ┌──────────────┐
│    users     │──────────│    orders    │──────────│  detail_order  │──────────│   products   │
├──────────────┤          ├──────────────┤          ├────────────────┤          ├──────────────┤
│ id_user  PK  │          │ id_order PK  │          │ id_detail  PK  │          │ id_product PK│
│ name         │          │ id_user  FK  │          │ id_order   FK  │          │ name         │
│ email UNIQUE │          │ date_order   │          │ id_product FK  │          │ description  │
│ password     │          │ state        │          │ quantity  (>0) │          │ price  (>=0) │
│ phone        │          │ total        │          │ unit_price     │          │ stock  (>=0) │
│ address      │          └──────────────┘          └────────────────┘          │ image_url    │
│ city         │                                                                │ active       │
└──────────────┘                                                                └──────────────┘
```

- Los montos son `DECIMAL(10,2)` y en Java `BigDecimal`.
- `detail_order.unit_price` guarda el precio **al momento de la compra**: si el precio del producto
  cambia después, las órdenes existentes conservan su valor.
- `orders.total` = Σ `quantity × unit_price` de sus detalles; lo calcula el servicio.
- Borrar una orden borra sus detalles (`ON DELETE CASCADE`).
- Restricciones `CHECK` en la base: precio y stock no negativos, cantidad mayor que cero y estado
  dentro de los cuatro valores válidos.
- Índices: `orders(id_user)`, `detail_order(id_product)` y `products(name)`.
- En JPQL la entidad de órdenes se llama `PurchaseOrder`, porque `ORDER` es palabra reservada.

---

## Datos iniciales

`data.sql` carga en cada arranque:

| Tabla | Filas | Contenido |
|---|---|---|
| `users` | 1 | Ana Pérez (`ana.perez@ejemplo.com`) |
| `products` | 12 | 10 activos y 2 inactivos (11 Bufanda y 12 Gafas) |
| `orders` | 15 | 6 `SHIPPED`, 4 `PAID`, 3 `PENDING` y 2 `CANCELLED` |
| `detail_order` | 34 | Detalles de esas órdenes; los totales se calculan al final del script |

> **Contraseña del usuario inicial:** solo se almacena su hash BCrypt. Si necesitas una conocida, actualízala con
> `PUT /api/users/1` enviando el campo `password`, o crea un usuario nuevo con `POST /api/users`.

---

## API REST

URL base: `http://localhost:8080`. Todas las peticiones y respuestas son JSON.

### Paginación

Los listados aceptan `page` (desde 0), `size` (20 por defecto) y `sort` (`campo,asc|desc`).
En productos, `size` se limita a 100. La respuesta tiene esta forma:

```json
{ "content": [ ... ], "page": 0, "size": 20, "totalElements": 15, "totalPages": 1 }
```

### Usuarios — `/api/users`

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| GET | `/api/users` | Lista paginada | 200 |
| GET | `/api/users/{id}` | Consulta por id | 200, 404 |
| POST | `/api/users` | Crea un usuario | 201, 400, 409 (email duplicado) |
| PUT | `/api/users/{id}` | Todos los campos son opcionales y solo se modifican los enviados (`name`/`email`, si vienen, no pueden estar en blanco) | 200, 400, 404, 409 |
| DELETE | `/api/users/{id}` | Elimina si no tiene órdenes | 204, 404, 409 |

```bash
curl -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{
  "name": "Bruno Díaz",
  "email": "bruno.diaz@ejemplo.com",
  "password": "una-clave-segura",
  "phone": "+57 310 000 0000",
  "address": "Carrera 7 # 45-10",
  "city": "Medellín"
}'
```

Validaciones: `name` y `email` obligatorios (máx. 150), email con formato válido, `password` de 8 a
72 caracteres (obligatoria al crear). La respuesta nunca incluye la contraseña.

### Productos — `/api/products`

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| GET | `/api/products` | Búsqueda paginada con filtros `id`, `name`, `active` | 200 |
| GET | `/api/products/{id}` | Consulta por id (incluye inactivos) | 200, 404 |
| POST | `/api/products` | Crea un producto (`active` es `true` si no se envía) | 201, 400 |
| PUT | `/api/products/{id}` | Actualiza todos los campos (`active` se conserva si no se envía) | 200, 400, 404 |
| DELETE | `/api/products/{id}` | Borrado lógico (`active = false`) | 204, 404 |
| PATCH | `/api/products/{id}/stock` | Suma (positivo) o resta (negativo) unidades | 200, 400, 404, 409 |

```bash
# Búsqueda por nombre (parcial, sin distinguir mayúsculas)
curl 'http://localhost:8080/api/products?name=CAMI'

# Búsqueda por id
curl 'http://localhost:8080/api/products?id=3'

# Productos inactivos
curl 'http://localhost:8080/api/products?active=false'

# Ajuste de inventario: retirar 5 unidades
curl -X PATCH http://localhost:8080/api/products/1/stock -H 'Content-Type: application/json' \
     -d '{ "quantity": -5 }'
```

Por defecto la búsqueda devuelve solo productos activos. Validaciones: `name` obligatorio,
`price` ≥ 0 con máximo 2 decimales, `stock` ≥ 0 y `imageUrl` con formato de URL.

### Órdenes — `/api/orders`

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| GET | `/api/orders` | Lista paginada con filtros opcionales `idUser` y `state` | 200, 400 |
| GET | `/api/orders/{id}` | Orden con sus detalles | 200, 404 |
| POST | `/api/orders` | Crea una orden `PENDING` y descuenta stock | 201, 400, 404, 409 |
| PUT | `/api/orders/{id}` | Reemplaza los ítems (solo en `PENDING`) | 200, 400, 404, 409 |
| PATCH | `/api/orders/{id}/state` | Cambia el estado | 200, 400, 404, 409 |
| DELETE | `/api/orders/{id}` | Elimina (solo en `PENDING` o `CANCELLED`) | 204, 404, 409 |

```bash
# Crear
curl -X POST http://localhost:8080/api/orders -H 'Content-Type: application/json' -d '{
  "idUser": 1,
  "items": [
    { "idProduct": 1, "quantity": 2 },
    { "idProduct": 2, "quantity": 1 }
  ]
}'

# Pagar
curl -X PATCH http://localhost:8080/api/orders/16/state -H 'Content-Type: application/json' \
     -d '{ "state": "PAID" }'

# Listar las pendientes del usuario 1
curl 'http://localhost:8080/api/orders?idUser=1&state=PENDING'
```

Respuesta de una orden:

```json
{
  "idOrder": 16,
  "idUser": 1,
  "userName": "Ana Pérez",
  "dateOrder": "2026-12-06T14:47:56",
  "state": "PENDING",
  "total": 229700.00,
  "details": [
    { "idDetail": 35, "idProduct": 1, "productName": "Camiseta básica",
      "quantity": 2, "unitPrice": 49900.00, "subtotal": 99800.00 },
    { "idDetail": 36, "idProduct": 2, "productName": "Jean clásico",
      "quantity": 1, "unitPrice": 129900.00, "subtotal": 129900.00 }
  ]
}
```

### Reportes — `/api/reports`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/reports/active-products` | Productos con `active = true`, ordenados por id |
| GET | `/api/reports/top-products?limit=5` | Más vendidos por unidades; desempata el monto vendido |
| GET | `/api/reports/top-customers?limit=5` | Clientes con más órdenes; desempata el monto gastado |

`limit` es opcional (5 por defecto) y debe estar entre 1 y 50; fuera de rango o no numérico
responde 400. En ambos rankings **las órdenes canceladas no cuentan**.

```json
// GET /api/reports/top-products?limit=2
[
  { "idProduct": 6, "name": "Medias deportivas (pack x3)", "unitsSold": 14, "totalSold": 418600.00 },
  { "idProduct": 1, "name": "Camiseta básica", "unitsSold": 11, "totalSold": 548900.00 }
]

// GET /api/reports/top-customers
[
  { "idUser": 1, "name": "Ana Pérez", "email": "ana.perez@ejemplo.com",
    "ordersCount": 13, "totalSpent": 4524600.00 }
]
```

---

## Reglas de negocio

### Órdenes e inventario

**Crear** (`POST`):
1. El usuario debe existir (404).
2. La orden debe tener al menos un ítem (400).
3. Los ítems repetidos del mismo producto se agrupan sumando cantidades.
4. Cada producto debe existir (404), estar activo (409) y tener stock suficiente para la cantidad
   agrupada (409).
5. **Todo se valida antes de modificar.** Solo si todos los ítems son válidos se descuenta el
   stock, se toma el precio actual de cada producto como `unit_price`, se calcula el total y se
   guarda la orden en `PENDING` con la fecha y hora actuales.

**Actualizar** (`PUT`):
- Solo en `PENDING` (409 en otro estado).
- El `idUser` no se puede cambiar (400).
- Los nuevos ítems pasan las mismas validaciones que al crear. El stock que la orden libera de sus
  ítems actuales cuenta como disponible: una orden con 2 unidades de un producto con stock 1 puede
  pasar a 3.
- Se repone el stock anterior, se descuenta el nuevo y se recalcula el total.

**Cambiar estado** (`PATCH /state`):

```
PENDING ──► PAID ──► SHIPPED
   │          │
   └────┬─────┘
        ▼
    CANCELLED
```

| Desde | Puede pasar a |
|---|---|
| `PENDING` | `PAID`, `CANCELLED` |
| `PAID` | `SHIPPED`, `CANCELLED` |
| `SHIPPED` | — (estado final) |
| `CANCELLED` | — (estado final) |

Cualquier otra transición responde 409. Pasar a `CANCELLED` **repone el stock** de todos los ítems.

**Eliminar** (`DELETE`):
- `PENDING`: repone el stock y elimina.
- `CANCELLED`: elimina sin reponer (el stock ya se repuso al cancelar).
- `PAID` o `SHIPPED`: no se puede (409).

**Concurrencia:** toda operación que modifica stock lee los productos con bloqueo pesimista
(`SELECT ... FOR UPDATE`), de modo que dos órdenes simultáneas sobre el mismo producto no pueden
vender más unidades de las disponibles.

### Productos

- `DELETE` es un borrado lógico: el producto queda con `active = false`, desaparece de la búsqueda
  por defecto y del reporte de activos, y no se puede agregar a nuevas órdenes. Se reactiva con
  `PUT` enviando `"active": true`.
- `PATCH /stock` no permite que el stock quede negativo (409).

### Usuarios

- El email es único (409 si ya existe).
- Un usuario con órdenes no se puede eliminar (409).
- La contraseña se cifra con BCrypt; en `PUT`, si no se envía, se conserva la actual.

---

## Manejo de errores

Todas las respuestas de error siguen el formato **Problem Details **, con
`Content-Type: application/problem+json`:

```json
{
  "type": "about:blank",
  "title": "Insufficient stock",
  "status": 409,
  "detail": "El producto 3 tiene 10 unidades disponibles y se solicitaron 11",
  "instance": "/api/orders"
}
```

Los errores de validación agregan la lista `errors` con el campo y el motivo:

```json
{
  "type": "about:blank",
  "title": "Validation failed",
  "status": 400,
  "detail": "La solicitud tiene campos inválidos",
  "instance": "/api/orders",
  "errors": [ { "field": "items[0].quantity", "message": "debe ser mayor que 0" } ]
}
```

| Situación | Excepción | HTTP | `title` |
|---|---|---|---|
| Cuerpo inválido (`@Valid`) | `MethodArgumentNotValidException` | 400 | Validation failed |
| JSON mal formado, parámetro de tipo incorrecto | Excepciones estándar de Spring MVC | 400 | — |
| Regla de negocio (sin ítems, cambio de usuario, `limit` fuera de rango) | `BusinessRuleException` | 400 | Business rule violation |
| Recurso inexistente | `ResourceNotFoundException` | 404 | Resource not found |
| Conflicto de estado (transición, email duplicado, producto inactivo, usuario con órdenes) | `ConflictException` | 409 | Conflict |
| Stock insuficiente | `InsufficientStockException` | 409 | Insufficient stock |
| Violación de restricción en la base | `DataIntegrityViolationException` | 409 | Data integrity violation |
| Error inesperado | `Exception` | 500 | Internal server error (sin detalles internos; se registra en el log) |

---

## Decisiones técnicas

| Decisión | Motivo |
|---|---|
| **Borrado lógico de productos** | Un producto con ventas no se puede borrar sin romper el historial de órdenes; `active` lo oculta conservando las referencias. |
| **Validar todo antes de modificar stock** | Una orden rechazada no deja cambios a medias, ni siquiera en memoria. |
| **Solo `spring-security-crypto`** | Se necesita BCrypt, no autenticación; el starter completo protegería todos los endpoints sin que se haya pedido. |
| **Records como DTOs** | Inmutables, concisos y separan el contrato de la API del modelo JPA. |
| **Problem Details** | Formato estándar de errores, soportado nativamente por Spring. |

---

## Estrategia de pruebas

| Tipo | Herramienta | Clases |
|---|---|---|
| Esquema y datos iniciales | `@SpringBootTest` | `SchemaTest`, `DataSeedTest`, `ThomasApplicationTests` |
| Manejo de errores | `@WebMvcTest` | `GlobalExceptionHandlerTest` |
| Utilidades | Unitarias | `PasswordConfigTest`, `PageResponseTest`, `OrderStateTest` |
| Repositorios y consultas | `@DataJpaTest` (H2) | `UserRepositoryTest`, `ProductRepositoryTest`, `OrderRepositoryTest`, `ReportQueriesTest`, `ProductServiceSearchTest`, `OrderServicePersistenceTest` |
| Servicios | Unitarias con Mockito | `UserServiceTest`, `ProductServiceTest`, `OrderServiceCreateTest`, `OrderServiceUpdateTest`, `ReportServiceTest` |
| Controladores | `@WebMvcTest` + MockMvc | `UserControllerTest`, `ProductControllerTest`, `OrderControllerTest`, `ReportControllerTest` |
| Integración de punta a punta | `@SpringBootTest` + MockMvc | `EcommerceIntegrationTest` |

**`EcommerceIntegrationTest`** recorre los flujos que cruzan módulos contra la aplicación completa:
crear, pagar y enviar una orden; cancelar y reponer stock; rechazo por stock insuficiente sin cambios
en la base; usuario con órdenes no eliminable; borrado lógico y reactivación de un producto; y
rechazo del cambio de usuario en una orden. Usa su propia base en memoria (`jdbc:h2:mem:e2e`) para
no interferir con las demás pruebas y no es transaccional: los cambios se confirman como en
producción.

---
