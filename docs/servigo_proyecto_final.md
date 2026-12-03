# Servigo — Proyecto final Programación V

API RESTful con Java Spring Boot (arquitectura hexagonal) para **Servigo**, un marketplace colombiano de servicios tipo Rappi para personas que ofrecen trabajo. Hay dos tipos de cuenta: **cliente** (quien necesita el servicio) y **proveedor** (quien lo ofrece).

Flujo del negocio que cubre la entrega:

1. El proveedor publica su servicio con precio en pesos (COP), descripción, categoría, modalidad (en persona, a domicilio o ambas), ubicación en el mapa, planes por niveles y horarios de atención.
2. El cliente busca por texto, categoría, modalidad, precio o ciudad, o busca en el mapa los servicios cercanos, y consulta el detalle.
3. El cliente agenda fecha y hora, solo si la cita completa cabe en un horario real del proveedor y no se cruza con otra cita ya aceptada.
4. El proveedor acepta o rechaza la solicitud y, al terminar, la marca como completada; queda en el historial de ambos.

> Esta es la versión ajustada al alcance entregado. El documento original planteaba 15 requerimientos; aquí se priorizaron **10**, los que completan el flujo principal (publicar → buscar → agendar → aceptar → completar). Se conserva la numeración original (RF01 a RF15) para que cada requerimiento sea trazable; los que quedan fuera están en la sección 4.5.

---

## 1. Entidades

| Entidad (tabla) | Qué representa |
|---|---|
| `profiles` | Usuarios del sistema. Cada uno es `CLIENT` o `PROVIDER` (excluyentes). Guarda el perfil y el estado de validación de identidad. |
| `service_categories` | Catálogo administrable de categorías (Plomería, Limpieza...). Reemplaza el ENUM del diseño original para poder crear, editar y desactivar categorías sin cambiar el código. |
| `services` | Servicio publicado por un proveedor: precio en COP, categoría, modalidad, ubicación en el mapa (latitud y longitud) y duración. |
| `service_plans` | Planes por niveles de un servicio (Básico, Premium...). Opcionales. |
| `service_schedules` | Horarios de atención por día de la semana. Con ellos se valida que una cita sea posible. |
| `service_requests` | Solicitud o cita que un cliente agenda a un servicio (fecha, hora, duración, estado). Al completarse queda como historial. |

Las tablas del chat (`service_messages`) y del trayecto en vivo (`trip_tracking`) siguen diseñadas en `servigo_schema.sql`, pero no se implementan en esta versión (ver 4.5).

## 2. Modelo entidad-relación

```mermaid
erDiagram
    PROFILES ||--o{ SERVICES : "publica (provider)"
    SERVICE_CATEGORIES ||--o{ SERVICES : clasifica
    SERVICES ||--o{ SERVICE_PLANS : tiene
    SERVICES ||--o{ SERVICE_SCHEDULES : "atiende en"
    SERVICES ||--o{ SERVICE_REQUESTS : recibe
    PROFILES ||--o{ SERVICE_REQUESTS : "solicita (client)"
    PROFILES ||--o{ SERVICE_REQUESTS : "atiende (provider)"

    PROFILES {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar phone
        text bio
        varchar avatar_url
        enum user_type "CLIENT | PROVIDER"
        varchar identity_document_url
        enum identity_status "NOT_SUBMITTED | PENDING | APPROVED | REJECTED"
        timestamp created_at
        timestamp updated_at
    }
    SERVICE_CATEGORIES {
        bigint id PK
        varchar name UK
        text description
        boolean active
    }
    SERVICES {
        bigint id PK
        bigint provider_id FK
        bigint category_id FK
        varchar title
        text description
        numeric price "COP"
        enum service_mode "IN_PERSON | AT_HOME | BOTH"
        varchar location
        numeric latitude
        numeric longitude
        int duration_minutes
        varchar image_url
        boolean is_active
        timestamp created_at
        timestamp updated_at
    }
    SERVICE_PLANS {
        bigint id PK
        bigint service_id FK
        varchar name "UNIQUE por servicio"
        text description
        numeric price "COP"
    }
    SERVICE_SCHEDULES {
        bigint id PK
        bigint service_id FK
        int day_of_week "0=Domingo ... 6=Sabado"
        time start_time
        time end_time
    }
    SERVICE_REQUESTS {
        bigint id PK
        bigint service_id FK
        bigint client_id FK
        bigint provider_id FK
        date requested_date
        time requested_time
        int duration_minutes
        text message
        enum status "PENDING | ACCEPTED | REJECTED | COMPLETED"
        timestamp completed_at
        timestamp created_at
        timestamp updated_at
    }
```

### Relaciones y cardinalidades

- Un `profile` con rol `PROVIDER` publica **muchos** `services`; cada servicio tiene **un** proveedor (1:N).
- Una `service_category` clasifica **muchos** `services`; cada servicio pertenece a **una** categoría (1:N).
- Un `service` tiene **0..N** `service_plans` y **0..N** `service_schedules` (1:N, se guardan y borran junto con el servicio).
- Un `service` recibe **0..N** `service_requests`. Cada solicitud la crea **un** cliente (`client_id`) y va dirigida a **un** proveedor (`provider_id`, copiado del servicio).

### Tipos enumerados

| Tipo | Valores |
|---|---|
| `UserType` | `CLIENT`, `PROVIDER` |
| `IdentityStatus` | `NOT_SUBMITTED`, `PENDING`, `APPROVED`, `REJECTED` |
| `ServiceMode` | `IN_PERSON` (en persona), `AT_HOME` (a domicilio), `BOTH` |
| `RequestStatus` | `PENDING`, `ACCEPTED`, `REJECTED`, `COMPLETED` |

## 3. Reglas de negocio: dónde se aplica cada una

El esquema lo genera Hibernate a partir de las entidades JPA, así que la base conserva las restricciones de integridad básicas (llaves foráneas, `NOT NULL`, únicos). Las reglas de negocio se aplican en los servicios de la capa de aplicación y en Spring Security.

| Regla | Dónde se aplica | Respuesta si se incumple |
|---|---|---|
| Rol `CLIENT` o `PROVIDER`; el JWT lo lleva como claim | `AuthService`, `JwtAuthenticationFilter` | — |
| Correo único | `AuthService` + `UNIQUE (email)` | 409 |
| Solo proveedores publican y editan servicios | `@PreAuthorize("hasRole('PROVIDER')")` + `ServiceOfferingService` | 403 |
| Precio en COP > 0, ubicación, coordenadas y categoría obligatorias | Bean Validation en los DTO | 400 |
| La categoría debe existir y estar activa | `ServiceOfferingService` | 404 |
| Horario con inicio < fin y sin traslapes el mismo día; planes sin nombre repetido | `ServiceOfferingService` | 400 |
| El proveedor gestiona solo lo suyo | `ServiceOfferingService` compara el dueño con el usuario del JWT | 403 |
| Servicios activos visibles para todos; un inactivo solo lo ve su dueño | `ServiceOfferingService` y el filtro del catálogo | 404 (no revela que existe) |
| Del proveedor solo se expone id y nombre, nunca correo ni teléfono | DTO de respuesta | — |
| Solo un cliente agenda solicitudes, y nunca sobre su propio servicio | `@PreAuthorize("hasRole('CLIENT')")` + `ServiceRequestService` | 403 / 400 |
| La cita debe ser futura (hora de Colombia) y caber completa en un horario real del proveedor | `ServiceRequestService` | 400 |
| **Citas sin duplicar**: dos citas aceptadas del mismo proveedor no pueden cruzarse en `[inicio, inicio + duración)` | `ServiceRequestService` al agendar y al aceptar, con bloqueo `SELECT ... FOR UPDATE` del proveedor para que dos aceptaciones simultáneas no pasen ambas | 409 |
| Solo el proveedor de la solicitud cambia su estado | `ServiceRequestService` | 403 |
| Transiciones válidas: `PENDING → ACCEPTED`, `PENDING → REJECTED`, `ACCEPTED → COMPLETED` | `RequestStatus.puedeCambiarA` | 409 |
| Al completar se guarda `completed_at` | `ServiceRequestService` | — |
| `created_at` y `updated_at` automáticos | `@PrePersist` / `@PreUpdate` en las entidades | — |

Supuestos tomados:

- La duración de la cita sale de `services.duration_minutes` (por defecto 60) y el proveedor se copia del servicio; el cliente no los envía.
- Las solicitudes pendientes no ocupan la agenda: varios clientes pueden pedir el mismo horario y el proveedor acepta una. Al aceptar se vuelve a verificar el cruce.
- Una cita que empieza justo cuando termina otra no se cruza (intervalos semiabiertos).
- La búsqueda en el mapa usa la fórmula de haversine sobre un radio máximo de 50 km.

## 4. Requerimientos funcionales del API (10)

Base: `/api/v1`. Autenticación con JWT (Spring Security). "Público" = sin token. Los planes y horarios de un servicio no tienen endpoints propios: se envían **dentro** del cuerpo al publicar o editar el servicio (`plans[]` y `schedules[]`) y se devuelven en el detalle.

### 4.1 Autenticación (`profiles`)

| ID | Requerimiento | Método y ruta | Acceso |
|---|---|---|---|
| RF01 | Registrar usuario con correo, contraseña, nombre y rol (`CLIENT` o `PROVIDER`) | `POST /api/v1/auth/register` | Público |
| RF02 | Iniciar sesión y recibir un JWT | `POST /api/v1/auth/login` | Público |

### 4.2 Servicios (`services`, con `service_plans` y `service_schedules`)

| ID | Requerimiento | Método y ruta | Acceso |
|---|---|---|---|
| RF03 | Publicar servicio: precio en COP, categoría, modalidad, ubicación en el mapa, duración, y opcionalmente planes y horarios | `POST /api/v1/servicios` | `PROVIDER` |
| RF04 | Buscar en el catálogo de servicios activos por texto, categoría, modalidad, rango de precio y ciudad, con paginación | `GET /api/v1/servicios` | Público |
| RF05 | Buscar en el mapa: servicios cercanos a una coordenada dentro de un radio, ordenados por distancia | `GET /api/v1/servicios/cercanos?lat=&lng=&radiusKm=` | Público |
| RF06 | Consultar el detalle de un servicio (incluye planes, horarios y proveedor) | `GET /api/v1/servicios/{id}` | Público (activos) / dueño |
| RF07 | Editar mi servicio, sus planes y horarios, o desactivarlo (`active: false`) | `PUT /api/v1/servicios/{id}` | Dueño |

### 4.3 Solicitudes (`service_requests`)

| ID | Requerimiento | Método y ruta | Acceso |
|---|---|---|---|
| RF09 | Agendar solicitud: valida servicio activo, fecha futura, que la cita quepa en un horario real del proveedor, que no se cruce con una cita aceptada y que el cliente no sea el proveedor | `POST /api/v1/solicitudes` | `CLIENT` |
| RF10 | Listar mis solicitudes (el cliente ve las que hizo; el proveedor, las que recibió), con filtro opcional por `status` | `GET /api/v1/solicitudes/mias` | Autenticado |
| RF11 | Cambiar estado: aceptar o rechazar (al aceptar valida que no se cruce con otra cita) y completar (guarda `completedAt`) | `PATCH /api/v1/solicitudes/{id}/estado` | Proveedor de la solicitud |

### 4.4 Funcionalidad de apoyo: categorías (`service_categories`)

No se cuenta dentro de los 10 requerimientos porque en el diseño original la categoría era un ENUM. Al convertirla en tabla se agregó su administración:

| Método y ruta | Acceso | Descripción |
|---|---|---|
| `GET /api/v1/categorias`, `GET /api/v1/categorias/{id}` | Público | Lista de categorías activas (cacheada en Redis) y detalle |
| `POST`, `PUT /{id}`, `DELETE /{id}` en `/api/v1/categorias` | `PROVIDER` | Crear, editar y desactivar (borrado lógico) |
| `POST /api/v1/categorias/cola` | `PROVIDER` | Crear de forma asíncrona vía RabbitMQ (responde 202) |

### 4.5 Qué quedó fuera de esta versión

| ID original | Funcionalidad | Por qué se pospone |
|---|---|---|
| RF08 | Consultar la disponibilidad de una fecha | La misma regla se aplica al agendar (RF09): una cita fuera del horario o cruzada se rechaza con el motivo. Exponerla como consulta es el siguiente paso natural. |
| RF12, RF13 | Chat entre cliente y proveedor (enviar mensaje e historial) | Depende de una solicitud aceptada; se priorizó cerrar el flujo de agendamiento. El modelo (`service_messages`) y el filtro de teléfonos y correos están diseñados en el script SQL. |
| RF14, RF15 | Trayecto en vivo "voy en camino" | Depende del chat y de una solicitud aceptada; diseñado en `trip_tracking`. |
| — | Consultar o actualizar mi perfil, cargar documento de identidad | Los campos existen en `profiles`; se agrega en una versión posterior. |
| — | Eliminar un servicio | Se reemplaza por desactivarlo con RF07 (conserva el historial de citas). |

### 4.6 Códigos de respuesta

`200/201/202` éxito · `204` sin contenido · `400` datos inválidos (Bean Validation, reglas de negocio, parámetros o JSON mal formados) · `401` credenciales inválidas · `403` sin token, rol incorrecto o no es el dueño · `404` no existe (o está inactivo y no es el dueño) · `409` conflicto (correo o categoría duplicados, cita cruzada, transición de estado inválida).

## 5. Requisitos técnicos del curso

| Criterio | Cómo se cumple |
|---|---|
| Arquitectura hexagonal completa | `domain` (modelos y excepciones sin JPA), `application` (puertos `in`/`out` y servicios) e `infrastructure` (adaptadores REST, persistencia, seguridad, mensajería, batch y cron) |
| Requerimientos funcionales | Los 10 de la sección 4, verificados de punta a punta contra PostgreSQL |
| Uso de cache | Redis con `@Cacheable` / `@CacheEvict` en el listado de categorías (TTL de 60 minutos) |
| Jobs y CronServices | Spring Batch con dos jobs (Tasklet de reporte del catálogo y chunk de proveedores sin identidad aprobada) disparados por `CronService` con `@Scheduled` |
| Seguridad con JWT, usuarios y roles | Spring Security sin sesión, JWT con el rol como claim, `@PreAuthorize` por rol y validación de propiedad en los servicios |
| Pruebas unitarias | JUnit 5 + Mockito, `@WebMvcTest` con seguridad para los controllers y `@DataJpaTest` sobre H2 para los adaptadores; JaCoCo exige mínimo 80 % de cobertura en `mvn verify` |
| Manejo de colas con AMQP | RabbitMQ (CloudAMQP) con exchange directo, cola durable y consumer que reutiliza el caso de uso de categorías |

## 6. Estructura del proyecto

Paquete raíz `com.example.servigohex`:

```
com.example.servigohex
├── domain
│   ├── models       ← Profile, ServiceCategory, ServiceOffering, ServicePlan, ServiceSchedule,
│   │                  ServiceRequest, ServiceSearchCriteria, PageResult, GeoUtils...
│   ├── enums        ← UserType, IdentityStatus, ServiceMode, RequestStatus
│   └── exceptions   ← ResourceNotFound, DuplicateEmail, ForbiddenOperation, BusinessValidation,
│                      InvalidRequestState, ScheduleConflict...
├── application
│   ├── ports
│   │   ├── in       ← AuthUseCase, ServiceCategoryUseCase, ServiceOfferingUseCase,
│   │   │              ServiceRequestUseCase, mensajería y reportes
│   │   └── out      ← repositorios, PasswordEncoderPort, TokenProviderPort, publicador de mensajes
│   └── services     ← implementan los casos de uso y concentran las reglas de negocio
└── infrastructure
    ├── adapters
    │   ├── in
    │   │   ├── rest       ← controllers, DTO con Bean Validation, mappers, filtro JWT, manejo global de errores
    │   │   ├── messaging  ← consumer de RabbitMQ
    │   │   ├── batch      ← reader, processor, writer y tasklet
    │   │   └── cron       ← CronService
    │   └── out
    │       ├── persistence ← entidades JPA, repositorios Spring Data, mappers y *PersistenceAdapter
    │       ├── security    ← BCryptPasswordAdapter, JwtTokenAdapter
    │       └── messaging   ← publicador con RabbitTemplate
    └── config        ← SecurityConfig, Redis, RabbitMQ, jobs de Batch, reloj, OpenAPI, clase principal
```

Recorrido de una petición (ejemplo RF11, aceptar una solicitud):

`ServiceRequestController` → `ServiceRequestUseCase` (puerto in) → `ServiceRequestService` (verifica que sea el proveedor, que la transición sea válida, bloquea la agenda del proveedor y comprueba que no haya cruces) → `ServiceRequestRepositoryPort` (puerto out) → `ServiceRequestPersistenceAdapter` → repositorio Spring Data → PostgreSQL.

Regla práctica: `domain` no importa nada de Spring ni de JPA; `application` solo usa las anotaciones de Spring para inyección (`@Service`), cache y transacciones; el resto del framework vive en `infrastructure`.

## 7. Cómo probarlo

1. Crear la base `servigo` en PostgreSQL y tener Redis y una instancia de RabbitMQ (por ejemplo CloudAMQP).
2. Configurar las variables `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST`, `REDIS_PASSWORD`, `RABBITMQ_URL` y `JWT_SECRET` (ver el README).
3. `mvn spring-boot:run` y abrir Swagger en `http://localhost:8083/swagger-ui.html`.
4. `mvn verify` corre las pruebas y la verificación de cobertura.
