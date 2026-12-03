# Servigo

API RESTful en Spring Boot con **arquitectura hexagonal** (`domain` / `application` / `infrastructure`), **autenticación JWT** y **cache con Redis**, construida para el proyecto final de Programación V (Servigo: marketplace de servicios tipo Rappi).

Cubre **10 requerimientos funcionales** (detalle, alcance y lo que quedó fuera en [docs/servigo_proyecto_final.md](docs/servigo_proyecto_final.md)):

- **Profile**: registro y login JWT (RF01, RF02).
- **ServiceOffering**: servicios con planes y horarios anidados; publicar, catálogo con filtros, búsqueda en el mapa, detalle y edición (RF03-RF07).
- **ServiceRequest**: agendar citas dentro del horario real del proveedor y sin cruces, listar mis solicitudes y aceptar, rechazar o completar (RF09-RF11).
- **ServiceCategory** (apoyo): catálogo de categorías con CRUD, cache en Redis y creación asíncrona vía RabbitMQ. Las categorías son una tabla, no un ENUM.

## Arquitectura

```
com.example.servigohex
├── domain
│   ├── models        # Profile, ServiceCategory, enums (sin anotaciones de Spring/JPA)
│   └── exceptions    # ResourceNotFoundException, DuplicateEmailException, ...
├── application
│   ├── ports
│   │   ├── in         # AuthUseCase, ServiceCategoryUseCase
│   │   └── out        # ProfileRepositoryPort, ServiceCategoryRepositoryPort,
│   │                   # PasswordEncoderPort, TokenProviderPort
│   └── services       # AuthService, ServiceCategoryService (implementan los casos de uso)
└── infrastructure
    ├── adapters
    │   ├── in/rest     # controllers, dto, mappers (MapStruct), security (filtro JWT), exceptions
    │   └── out         # persistence (entities, repositories JPA, mappers, *PersistenceAdapter)
    │                   # security (BCryptPasswordAdapter, JwtTokenAdapter)
    └── config          # SecurityConfig, RedisConfig, RedisCacheConfig, OpenApiConfig, main class
```

Regla: `domain` y `application` no dependen de Spring ni de JPA (salvo la anotación `@Service` en los servicios de aplicación, para inyección de dependencias); solo `infrastructure` conoce el framework.

## Requisitos

- Java 17
- Maven (o el wrapper `mvnw`)
- PostgreSQL corriendo localmente
- Redis corriendo localmente (por ejemplo, un contenedor Docker)
- Una instancia de RabbitMQ (CloudAMQP, plan gratis, o local)

## Configuración

Variables de entorno (todas con valores por defecto para desarrollo local en `application.yaml`):

| Variable | Default | Descripción |
|---|---|---|
| `DB_USERNAME` | `postgres` | Usuario de PostgreSQL |
| `DB_PASSWORD` | `root` | Password de PostgreSQL |
| `REDIS_HOST` | `localhost` | Host de Redis |
| `REDIS_PORT` | `6379` | Puerto de Redis |
| `REDIS_PASSWORD` | `admin` | Password de Redis |
| `JWT_SECRET` | (clave de desarrollo) | Secreto para firmar los JWT — **cambiar en producción** |
| `RABBITMQ_URL` | `amqp://guest:guest@localhost:5672` | URL AMQP de RabbitMQ (p. ej. la *AMQP URL* de CloudAMQP). **No guardarla en el repo** |
| `BATCH_CRON` | `0 * * * * *` (cada minuto) | Cron que dispara los jobs de Spring Batch; `-` lo desactiva |

La base de datos se llama `servigo` (créala antes de arrancar: `CREATE DATABASE servigo;`). Las tablas las crea Hibernate solas (`ddl-auto: update`).

## Cómo correrla

```bash
mvn spring-boot:run
```

La app queda en `http://localhost:8083`.

- Swagger UI: `http://localhost:8083/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8083/v3/api-docs`

## Endpoints

### Auth (`/api/v1/auth`)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/register` | Público | Registra un perfil (`CLIENT` o `PROVIDER`) |
| POST | `/login` | Público | Login, retorna un JWT |

### Categorías (`/api/v1/categorias`)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/` | Público | Lista categorías activas (cacheada en Redis, TTL 60 min) |
| GET | `/{id}` | Público | Busca una categoría por id |
| POST | `/` | Solo `PROVIDER` | Crea una categoría (invalida el cache) |
| PUT | `/{id}` | Solo `PROVIDER` | Actualiza una categoría (invalida el cache) |
| DELETE | `/{id}` | Solo `PROVIDER` | Desactiva una categoría — borrado lógico, nunca físico (invalida el cache) |

### Categorías vía cola (`/api/v1/categorias/cola`) — RabbitMQ

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/` | Solo `PROVIDER` | Publica la categoría en RabbitMQ y responde `202`; `ServiceCategoryCreationConsumer` la crea con el mismo caso de uso del REST |

Exchange `servigo.exchange` → cola `servigo.categorias.creacion` (routing key `categorias.creacion`). El consumer reintenta 3 veces y luego descarta el mensaje (p. ej. nombre duplicado).

### Servicios (`/api/v1/servicios`) — RF03 a RF07

| RF | Método | Ruta | Acceso | Descripción |
|---|---|---|---|---|
| RF03 | POST | `/` | Solo `PROVIDER` | Publica un servicio con precio (COP), categoría, modalidad, ubicación, duración, y opcionalmente `plans[]` y `schedules[]` |
| RF04 | GET | `/?q=&categoryId=&mode=&minPrice=&maxPrice=&city=&page=&size=` | Público | Catálogo de servicios activos, paginado (máx. 50 por página), del más reciente al más antiguo |
| RF05 | GET | `/cercanos?lat=&lng=&radiusKm=` | Público | Servicios activos a máximo `radiusKm` (1-50, por defecto 5), ordenados por distancia, con `distanceKm` |
| RF06 | GET | `/{id}` | Público (activos) / dueño | Detalle con planes, horarios y proveedor (solo id y nombre, nunca correo ni teléfono) |
| RF07 | PUT | `/{id}` | Dueño | Edita el servicio, sus planes y horarios, o lo desactiva con `"active": false` |

Reglas que aplica `ServiceOfferingService`:

- Solo un `PROVIDER` publica, y solo el dueño edita (`403` en otro caso). La categoría debe existir y estar activa (`404`).
- Horarios con `dayOfWeek` de 0 (domingo) a 6 (sábado), `startTime < endTime` y sin traslapes el mismo día; nombres de plan únicos sin distinguir mayúsculas (`400`).
- Filtro de modalidad: un servicio `BOTH` aparece al buscar `IN_PERSON` y también `AT_HOME`.
- Un servicio inactivo no sale en el catálogo ni en el mapa, y su detalle responde `404` a todos menos a su dueño (así no se revela que existe).
- Al editar, `plans`/`schedules` omitidos se conservan y una lista vacía los elimina; `active` omitido conserva el estado. Los planes se emparejan por nombre, así que editar el precio de "Básico" conserva su id.
- RF05 filtra primero por una caja de coordenadas en la base y después aplica el radio exacto con la fórmula de haversine.

### Solicitudes (`/api/v1/solicitudes`) — RF09 a RF11

| RF | Método | Ruta | Acceso | Descripción |
|---|---|---|---|---|
| RF09 | POST | `/` | Solo `CLIENT` | Agenda una cita (`serviceId`, `requestedDate`, `requestedTime`, `message`); queda `PENDING` |
| RF10 | GET | `/mias?status=` | Autenticado | El cliente ve las que hizo y el proveedor las que recibió, de la cita más reciente a la más antigua |
| RF11 | PATCH | `/{id}/estado` | Proveedor de la solicitud | `{"status": "ACCEPTED" \| "REJECTED" \| "COMPLETED"}` |

Reglas que aplica `ServiceRequestService`:

- La duración y el proveedor se copian del servicio. La cita debe ser futura (hora de Colombia, `app.zona-horaria`) y caber completa en un horario de ese día (`400`).
- Dos citas aceptadas del mismo proveedor no pueden cruzarse en `[inicio, inicio + duración)`: se verifica al agendar y otra vez al aceptar (`409`). Las pendientes no ocupan agenda.
- Al aceptar, la agenda del proveedor se bloquea con `SELECT ... FOR UPDATE` dentro de la transacción, para que dos aceptaciones simultáneas no pasen ambas la verificación.
- Transiciones válidas: `PENDING → ACCEPTED | REJECTED` y `ACCEPTED → COMPLETED` (`409` en otro caso); al completar se guarda `completedAt`.

## Spring Batch + Cron

`CronService` (`adapters/in/cron`) dispara con `@Scheduled` dos jobs, cada uno como adaptador de entrada que delega en un caso de uso de `application`:

- `reporteCategoriasJob` (Tasklet): cuenta categorías activas e inactivas a la fecha de corte.
- `reporteProveedoresPendientesJob` (chunk de 5: reader → processor → writer): reporta los proveedores cuya identidad no está aprobada.

Los jobs no corren al arrancar (`spring.batch.job.enabled=false`) y las tablas `batch_*` se crean solas en la base `servigo`.

## Pruebas y cobertura

```bash
mvn verify
```

Pruebas unitarias con JUnit 5 + Mockito (servicios, adaptadores, batch, cron, mensajería) y `@WebMvcTest` con Spring Security para los controllers. El adaptador de servicios se prueba con `@DataJpaTest` sobre H2 en memoria (filtros del catálogo, búsqueda por caja y sincronización de planes contra Hibernate real). Ninguna prueba necesita PostgreSQL, Redis ni RabbitMQ. JaCoCo genera el reporte en `target/site/jacoco/index.html` y `verify` falla si la cobertura de instrucciones baja del 80 % (excluye `config`, `dto`, `entities`, modelos y enums).

Códigos de respuesta: `200/201` éxito · `400` validación · `401` credenciales inválidas · `403` sin permiso/rol/token o no es el dueño · `404` no existe · `409` conflicto (correo o nombre duplicado). Los parámetros con tipo inválido (`?mode=FOO`), faltantes o un JSON mal formado responden `400`, no `500`.

## Roles y permisos

El JWT lleva el `userType` del perfil (`CLIENT` o `PROVIDER`) como claim `rol`. `JwtAuthenticationFilter` lo convierte en una autoridad de Spring Security con el prefijo `ROLE_` (`ROLE_CLIENT` / `ROLE_PROVIDER`), y los endpoints de escritura de `/api/v1/categorias` están protegidos con `@PreAuthorize("hasRole('PROVIDER')")`: un `CLIENT` autenticado recibe `403`, no `401` (la autenticación es válida, el permiso no).

## Probarla con Postman

En `postman/` hay una colección y un entorno listos:

1. Importa `postman/servigo.postman_collection.json` y `postman/servigo-local.postman_environment.json` en Postman.
2. Selecciona el entorno **Servigo - Local**.
3. Corre la carpeta **Auth** primero (genera el perfil y guarda el JWT en el entorno), y después **Categorias** (usa ese JWT para los endpoints protegidos).

Cada request trae su propio test de éxito o de error (409, 401, 403, 404, 400), y genera datos dummy únicos (email/nombre con timestamp) para poder correrse varias veces sin chocar con datos previos.

## Referencia

Estructura y patrones de JWT/cache basados en el repo de referencia del curso (`registro-academico`, rama `641B`), adaptados a los puertos (`PasswordEncoderPort`, `TokenProviderPort`) definidos en el diseño hexagonal de Servigo.
