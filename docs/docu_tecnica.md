# Documentación Técnica — Sistema de Gestión de Noticias INE
> **Proyecto:** API REST + Panel Administrativo de Noticias — Instituto Nacional de Estadística
> **Curso:** Desarrollo Backend con Java (clases C01–C14)
> **Tecnologías:** Spring Boot 4.2 · Java 21 · MySQL/MariaDB · Spring Security + JWT · RabbitMQ · Docker · Railway
> **Repositorio:** https://github.com/elemarb/noticias-ine-spring-boot
> **Instancia en línea:** https://noticias-ine-spring-boot-production.up.railway.app
> **Fecha:** Diciembre 2026

---

## Índice
1. [Descripción General](#1-descripción-general)
2. [Arquitectura del Sistema](#2-arquitectura-del-sistema)
3. [Estructura de Paquetes](#3-estructura-de-paquetes)
4. [Módulos y Componentes](#4-módulos-y-componentes)
5. [Modelo de Datos](#5-modelo-de-datos)
6. [API REST — Endpoints](#6-api-rest--endpoints)
7. [Seguridad](#7-seguridad)
8. [Mensajería con RabbitMQ](#8-mensajería-con-rabbitmq)
9. [Observabilidad y Diagnóstico](#9-observabilidad-y-diagnóstico)
10. [Decisiones de Diseño](#10-decisiones-de-diseño)
11. [Guía de Despliegue](#11-guía-de-despliegue)
12. [Ejecución de Pruebas](#12-ejecución-de-pruebas)
13. [Variables de Entorno](#13-variables-de-entorno)

---

## 1. Descripción General

El **Sistema de Gestión de Noticias INE** es una aplicación web institucional que permite:

- **Publicar, editar y eliminar noticias** del portal del Instituto, con saneado HTML anti-XSS en la escritura.
- **Consumir el contenido desde cualquier cliente** mediante una API REST documentada (Swagger/OpenAPI) cuya lectura es pública.
- **Administrar el contenido desde un panel web** con plantillas HTML servidas por el propio servidor (login por formulario, listado, alta, edición, detalle y baja).
- **Desacoplar los avisos por correo** de las noticias nuevas mediante mensajería asíncrona con RabbitMQ (publicación/consumo con reintentos y cola de mensajes muertos).
- **Autenticar clientes de la API con JWT** y autorizar las escrituras por roles (OPERADOR / SUPERVISOR / ADMIN).

El proyecto se construyó sobre una **base de datos legada** de un sistema anterior (tablas `noticias` y `admin` reales de la institución, con esquema heredado), lo que motivó varias decisiones de compatibilidad documentadas en la sección 10.

El sistema se distribuye de tres formas: **repositorio Git público** (código + documentación), **instancia local de desarrollo** (XAMPP + Docker) e **instancia en la nube** (Railway, desplegada automáticamente desde GitHub).

---

## 2. Arquitectura del Sistema

```
┌─────────────────────────────────────────────────────────────────┐
│                    Spring Boot 4.2 (:8080)                      │
│                                                                 │
│  Cadena de seguridad 1 (@Order 1)      Cadena 2 (@Order 2)      │
│  /api/**  · STATELESS · JWT Bearer     resto de URLs            │
│  · JwtAuthFilter                       · form-login + sesión    │
│  · CORS a orígenes locales             · CSRF habilitado        │
│  · errores JSON 401/403                · plantilla /login       │
│                                                                 │
│  controller/  AuthController          web/  HomeController       │
│  (REST JSON)  NoticiaController       (MVC) NoticiaWebController │
│                                         ·   DescargaManualCtrl   │
│            └──────────┬───────────────────┘                     │
│                       ▼                                         │
│  service/   NoticiaService (negocio + saneado)                  │
│             NoticiaEventosService (productor AMQP)              │
│             MailService (plantilla HTML + JavaMailSender)       │
│                       ▼                                         │
│  repository/ Spring Data JPA (NoticiaRepository,                │
│              UsuarioRepository, RefreshTokenRepository)         │
└───────┬───────────────────────┬─────────────────────┬───────────┘
        ▼                       ▼                     ▼
┌──────────────┐    ┌────────────────────┐   ┌──────────────────┐
│ MySQL/MariaDB│    │ RabbitMQ (AMQP)    │   │ SMTP             │
│ 3306         │    │ 5672 AMQP          │   │ (Papercut local) │
│ noticias     │    │ 15672 consola      │   └──────────────────┘
│ admin        │    └─────────┬──────────┘
│ jwt_refresh… │              ▼
└──────────────┘    listener/ NoticiaAvisoListener
                    (consume noticias.creada → MailService)
```

### Estilo arquitectónico

**Monolito modular**: todos los módulos (auth, noticias, mensajería, panel, distribución) conviven en un único proceso JVM, organizados en paquetes por responsabilidad con regla de dependencias estricta:

```
controller | web  →  service  →  repository  →  model
```

Ningún controller accede directamente a los repositorios y ninguna plantilla conoce SQL: las vistas solo reciben objetos de dominio o DTO. Las ventajas buscadas (despliegue de una sola unidad, transacciones locales, debugging directo) superan en alcance a los microservicios, que quedan fuera del objetivo del curso.

---

## 3. Estructura de Paquetes

```
proyecto-spring-boot/
├── pom.xml                              ← dependencias (Spring Boot 4.2, Java 21)
├── mvnw / mvnw.cmd                      ← Maven sin instalación
├── Dockerfile                           ← imagen multi-etapa (build → JRE 21)
├── docker-compose.yml                   ← broker RabbitMQ local
├── README.md · PARA-COMPANEROS.md       ← portada y guía de ejecución
├── docs/                                ← documentación técnica (esta carpeta)
├── manual/                              ← manual de desarrollo (HTML + PDF)
├── bruno/                               ← colección de requests de la API
├── base-de-datos/ine_demo.sql           ← dump de esquema + datos (UTF-8)
└── src/
    ├── main/java/com/example/demo/
    │   ├── DemoApplication.java             ← entry point (@SpringBootApplication)
    │   ├── controller/                      ← API REST
    │   │   ├── AuthController               ← login / refresh / logout JWT
    │   │   └── NoticiaController            ← CRUD /api/noticias + OpenAPI
    │   ├── security/                        ← infraestructura de seguridad
    │   │   ├── SeguridadConfig              ← DOS cadenas de filtros
    │   │   ├── JwtService                   ← firma/validación HS256
    │   │   ├── JwtAuthFilter                ← filtro Bearer del stateless
    │   │   ├── RefreshTokenService          ← rotación + revocación
    │   │   ├── UsuarioDetailsService        ← alta de Usuario Spring Security
    │   │   └── CompatiblePasswordEncoder    ← bcrypt + legado base64(SHA-256)
    │   ├── service/
    │   │   ├── NoticiaService               ← negocio, saneado, orden
    │   │   ├── NoticiaEventosService        ← productor AMQP
    │   │   └── MailService                  ← aviso HTML asíncrono
    │   ├── listener/
    │   │   └── NoticiaAvisoListener         ← @RabbitListener consumidor
    │   ├── repository/  (4 interfaces Spring Data JPA)
    │   ├── model/       (Noticia, Usuario, RefreshToken)
    │   ├── dto/         (request/response + NoticiaCreadaEvento)
    │   ├── web/         ← controladores MVC del panel + descargas + forms/
    │   ├── config/      (RabbitConfig, SwaggerConfig, ConfiguracionRecursos,
    │   │                 InformativoArranque)
    │   ├── exception/   (GlobalExceptionHandler, RecursoNoEncontradoException)
    │   └── util/        (SanitizadorHtml — OWASP)
    └── main/resources/
        ├── application.properties
        ├── templates/  index · login · error · noticias/* · emails/* · fragments/
        ├── static/     css/estilos.css · js/
        └── sql/jwt_schema.sql
```

---

## 4. Módulos y Componentes

### 4.1 `controller/` — API REST

| Clase | Responsabilidad |
|-------|----------------|
| `AuthController` | `POST /api/auth/login` (autentica, emite access + refresh), `POST /api/auth/refresh` (rota; reuso → 401), `POST /api/auth/logout` (revoca). Devuelve `TokenDTO` |
| `NoticiaController` | CRUD de `/api/noticias` con `@PreAuthorize` por verbo, anotaciones OpenAPI y esquema `bearerAuth` sobre la clase (Swagger muestra el botón *Authorize*) |

### 4.2 `security/` — Infraestructura de seguridad

| Clase | Responsabilidad |
|-------|----------------|
| `SeguridadConfig` | Define **dos** `SecurityFilterChain` con `@Order`: `/api/**` stateless (JWT, CSRF off, errores JSON) y el resto con sesión + form-login. Habilita `@EnableMethodSecurity` |
| `JwtService` | Genera y valida JWT HS256 (`app.jwt.secreto`); claims: `sub`, `roles`, `iat`, `exp` |
| `JwtAuthFilter` | Filtro `OncePerRequestFilter`: extrae el Bearer, valida y carga el `SecurityContext`; corre antes de `UsernamePasswordAuthenticationFilter` |
| `RefreshTokenService` | Persiste el hash SHA-256 del refresh (un solo uso, `vence` a 7 días), rotación y revocación |
| `UsuarioDetailsService` | Carga la fila de `admin`, filtra cuentas con `sw`/`active` ≠ 1 y traduce `nivel` a roles acumulativos |
| `CompatiblePasswordEncoder` | Verifica bcrypt → legado base64(SHA-256) → texto plano; re-hashea a bcrypt en el primer login legado exitoso |

### 4.3 `service/` — Lógica de negocio

| Clase | Responsabilidad |
|-------|----------------|
| `NoticiaService` | Crear/actualizar/listar/borrar; aplica `SanitizadorHtml` y orden `id DESC`. Dispara el evento `noticia.creada` al publicar (cubre REST **y** panel: el hook está en el service, no en el controller) |
| `NoticiaEventosService` | Productor: `rabbit.convertAndSend("noticias.exchange","noticia.creada",evento)` dentro de try/catch — sin broker, la noticia se crea igual (WARN en log) |
| `MailService` | Renderiza `templates/emails/noticia-creada.html` con el motor de plantillas (CSS inline) y envía vía `JavaMailSender`; propaga la excepción para que AMQP reintente |

### 4.4 `listener/` — Consumidor de eventos

| Clase | Responsabilidad |
|-------|----------------|
| `NoticiaAvisoListener` | `@RabbitListener(queues = "noticias.creada")`: recarga la noticia desde MySQL (fuente de verdad), descarta con ack si fue borrada, y delega en `MailService`. Cualquier excepción sube al framework → reintentos → DLQ |

### 4.5 `web/` — Panel MVC y distribución

| Clase | Responsabilidad |
|-------|----------------|
| `HomeController` | Dashboard `/` (contador de noticias, enlaces de documentación/consola) y vista de login `/login` |
| `NoticiaWebController` | ABM del panel: listar/buscar/nuevo/editar/detalle/guardar/eliminar (con `BindingResult` + validación y CSRF) |
| `DescargaManualController` | `GET /manual` (manual HTML desde disco), `GET /manual/descargar` (ZIP de documentación) y `GET /bruno/descargar` (ZIP de la colección Bruno reescribiendo el `baseUrl` a la instancia que responde) |
| `WebExceptionHandler` | Captura errores de los controladores del panel (devuelve `error.html`, no JSON) |
| `form/NoticiaForm` | Form-backed object del panel con anotaciones de Bean Validation |

### 4.6 `config/` — Infraestructura transversal

| Clase | Responsabilidad |
|-------|----------------|
| `RabbitConfig` | Declara al arrancar exchange direct, cola durable con argumentos dead-letter, DLX + DLQ, bindings y `RabbitTemplate` con `Jackson2JsonMessageConverter` |
| `SwaggerConfig` | Personalización OpenAPI (título/descripción de la API) |
| `ConfiguracionRecursos` | Mapea `/archivos/**` → `file:./uploads/**` (recursos subidos servidos como estáticos) |
| `InformativoArranque` | Banner de arranque con las URLs reales según `app.base-url` |

### 4.7 `util/` y `exception/`

| Componente | Responsabilidad |
|-----------|----------------|
| `SanitizadorHtml` | Whitelist OWASP java-html-sanitizer aplicada a título/contenido al escribir |
| `GlobalExceptionHandler` | `@RestControllerAdvice` con `ProblemDetail`-like en JSON: 400 validación, 404 inexistente, 409/500 |
| `RecursoNoEncontradoException` | Excepción de dominio → traduce a 404 |

---

## 5. Modelo de Datos

Esquema **heredado** del sistema anterior (espejo exacto en entidades JPA, `ddl-auto=none`). Columnas reales:

```
noticias                                    admin
├─ id        int  PK AUTO_INCREMENT         ├─ id        int PK AUTO_INCREMENT
├─ titulo    text NOT NULL                  ├─ cedula    varchar(15)
├─ contenido text NOT NULL                  ├─ nombre    varchar(60) NOT NULL
├─ texto     text NOT NULL                  ├─ apellido  varchar(60) NOT NULL
├─ enlace    text                           ├─ correo    varchar(60) NOT NULL
├─ archivo   varchar(200)                   ├─ id_org    varchar(2)
├─ carpeta   varchar(200)                   ├─ cargo     varchar(150)
├─ img       varchar(200) NOT NULL          ├─ celular   varchar(60)
├─ fecha     varchar(10) NOT NULL           ├─ direccion varchar(100)
├─ sw        int   (visible 0/1)            ├─ ciudad    varchar(30)
├─ band      int                           ├─ barrio    varchar(30)
├─ etiq      int                           ├─ nivel     int NOT NULL  ← 1/2/3
├─ ende      int                           ├─ usuario   varchar(15) NOT NULL
├─ ods       int                           ├─ pass      varchar(250) NOT NULL
└─ odsnew    int                           ├─ fecha_ant date · hora_ant time
                                           ├─ sw/active int (habilitación)
jwt_refresh_token (tabla nueva, única)     ├─ admin     int
├─ id         int PK                       ├─ view      int
├─ username   varchar
├─ token_hash varchar   ← SHA-256, un solo uso
├─ vence      datetime  ← 7 días
├─ usado      int
└─ creado_en  datetime
```

> **Nota:** a diferencia del modelo del curso (donde Hibernate crea las tablas con `ddl-auto=update`),
> aquí las tablas preexisten y la aplicación se acopla a ellas: `spring.jpa.hibernate.ddl-auto=none`.
> La relación entre entidades es inexistente por diseño: `admin` y `noticias` no se tocan en SQL;
> `jwt_refresh_token` se vincula solo por `username` (lógico, sin FK).

- **Roles acumulativos por `nivel`:** 1 → `OPERADOR` · 2 → +`SUPERVISOR` · 3 → +`ADMIN`.
- **Cuentas inhabilitadas:** cualquier fila con `sw ≠ 1` o `active ≠ 1` no puede autenticarse.
- La lista de noticias se ordena por `id DESC` (proxy monotónico del alta, coincide con el legado).

---

## 6. API REST — Endpoints

### Autenticación (pública)

| Método | URL | Acceso | Descripción |
|--------|-----|--------|-------------|
| `POST` | `/api/auth/login` | Público | Valida credenciales; devuelve `{accessToken, refreshToken, tokenType, expiresIn, user}` |
| `POST` | `/api/auth/refresh` | Público | Rotación: canjea el refresh por tokens nuevos (un solo uso; reuso → 401) |
| `POST` | `/api/auth/logout` | Público | Revoca el refresh vigente (204) |

### Noticias (API)

| Método | URL | Rol requerido | Descripción |
|--------|-----|---------------|-------------|
| `GET` | `/api/noticias` | Público | Lista todas, orden `id DESC` |
| `GET` | `/api/noticias/{id}` | Público | Detalle (404 JSON si no existe) |
| `POST` | `/api/noticias` | **OPERADOR** | Alta; valida (Bean Validation); dispara evento `noticia.creada` |
| `PUT` | `/api/noticias/{id}` | **SUPERVISOR** | Edición (saneando HTML) |
| `DELETE` | `/api/noticias/{id}` | **ADMIN** | Baja (204) |

### Panel (sesión iniciada; eliminar = ADMIN)

| Método | URL | Descripción |
|--------|-----|-------------|
| `GET` | `/` | Dashboard |
| `GET/POST` | `/login` · `/logout` | Autenticación por formulario (CSRF) |
| `GET` | `/noticias` · `/noticias/buscar` | Listado y búsqueda |
| `GET` | `/noticias/nuevo` · `/{id}` · `/{id}/editar` | Formularios |
| `POST` | `/noticias/guardar` | Alta/edición (dispara el mismo evento que REST) |
| `POST` | `/noticias/{id}/eliminar` | Baja (solo ADMIN) |
| `GET` | `/manual` · `/manual/descargar` · `/bruno/descargar` | Documentación online / ZIP docs / ZIP colección Bruno |
| `GET` | `/archivos/**` | Estáticos del directorio `uploads/` |

> La documentación interactiva completa está en **Swagger UI**: `/swagger-ui.html`
> (OpenAPI JSON en `/v3/api-docs`). Los requests listos para ejecutar viajan en `bruno/`.

---

## 7. Seguridad

### Flujo de autenticación de la API

```
Cliente                AuthController          JwtService / DB
  │  POST /api/auth/login {usuario, password}
  ├──────────────────────►│  authenticate()
  │                       ├──── UsuarioDetailsService ──► fila de admin
  │                       ├──── CompatiblePasswordEncoder.matches()
  │                       │      (bcrypt → legado b64(sha256) → plaintext;
  │                       │       si es legado: re-hashea a bcrypt)
  │                       ├──── JwtService.generarAccessToken()  → 900 s
  │                       ├──── RefreshTokenService.guardar(hash)→ 7 días
  │◄── 200 {accessToken, refreshToken, expiresIn:900, user{roles}}
  │
  │  GET /api/noticias/1        Authorization: Bearer <access>
  ├──────────────────────►[JwtAuthFilter valida firma+exp]──► recurso
```

### Las dos cadenas de filtros

| | Cadena 1 — API (`/api/**`, `@Order 1`) | Cadena 2 — Panel (resto, `@Order 2`) |
|---|---|---|
| Sesión | `STATELESS` (sin JSESSIONID) | `IF_REQUIRED` |
| CSRF | Deshabilitado | **Habilitado** (los POST del panel envían el token oculto) |
| Credencial | JWT Bearer | Form-login con plantilla `/login` propia |
| Autorización | `GET` público · `POST` `ROLE_OPERADOR` · `PUT` `ROLE_SUPERVISOR` · `DELETE` `ROLE_ADMIN` | Autenticado; eliminar = ADMIN |
| Errores | JSON 401/403 (estilo ProblemDetail) | Redirect a `/login?error` |
| Extras | `/api/auth/**`, Swagger y `/error` públicos; CORS a orígenes locales | Swagger también público (no matchea `/api/**`) |

### Token JWT

- **Algoritmo:** HMAC-SHA256 (`jjwt`), secreto ≥32 bytes desde `JWT_SECRETO`.
- **Access:** expira a los **900 s** (15 min, valor del curso). No se persiste.
- **Refresh:** **7 días**, se guarda como **hash SHA-256** en `jwt_refresh_token`, de **un solo uso** (rotación). Reutilizar uno ya usado invalida → 401. `/logout` revoca.
- **Claims:** `sub` = usuario, `roles` = lista derivada de `nivel`.

---

## 8. Mensajería con RabbitMQ

### ¿Por qué RabbitMQ?

Introduce **desacoplamiento temporal y de fallos**: crear la noticia (HTTP) no espera al envío de correo, que es lento e intermitente. Si el consumidor falla, el mensaje no se pierde: se reintenta y, agotados los intentos, queda disponible para inspección en la Dead Letter Queue. Además habilita a añadir consumidores nuevos (indexador, portal) sin tocar el CRUD.

### Topología (auto-declarada al arrancar por `RabbitConfig`)

```
productor                          broker                         consumidor
NoticiaEventosService  ──►  noticias.exchange (direct)
  routing key                    ├─ "noticia.creada" ─► noticias.creada ─► NoticiaAvisoListener
  "noticia.creada"               │     (durable)          │ reintentos 3x (backoff 2 s ×2)
                                 │     x-dead-letter ─────▼ (agotados, sin requeue)
                                 └ noticias.dlx (direct) ─► noticias.creada.dlq
                                     routing key "muerto"     (auditoría manual)
```

| Elemento | Valor real en el código |
|---------|-------|
| Exchange principal | `noticias.exchange` (tipo `direct`, durable) |
| Cola principal | `noticias.creada` (durable) |
| Routing key | `noticia.creada` |
| Exchange dead-letter | `noticias.dlx` |
| Cola dead-letter | `noticias.creada.dlq` (routing key `muerto`) |
| Argumentos de la cola | `x-dead-letter-exchange=noticias.dlx`, `x-dead-letter-routing-key=muerto` |
| Serialización | JSON (`Jackson2JsonMessageConverter`) — el cuerpo se lee en la consola |
| Fiabilidad | `listener.simple.retry.enabled=true` · `max-attempts=3` · `initial-interval=2000` · `multiplier=2.0` · `default-requeue-rejected=false` |

### Patrón "Claim Check"

> El mensaje **nunca** viaja con la entidad ni con datos pesados: solo metadatos mínimos.
> El consumidor vuelve a la base de datos por la versión autoritativa; si la noticia fue
> eliminada entre el evento y el consumo, simplemente ackea y descarta.

**`NoticiaCreadaEvento`** (payload real: `id`, `titulo`, `fecha`):

```json
{
  "id": 3104,
  "titulo": "Ciclo RabbitMQ E2E",
  "fecha": "2026-11-26"
}
```

### Política de degradación

- **Broker caído al crear:** el productor captura la excepción, registra WARN y **la noticia se crea igual**.
- **Fallo transitorio del consumidor** (p. ej. SMTP caído): 3 reintentos con backoff exponencial y luego el mensaje **muere en la DLQ** (nunca vuelve a la cola sana — `default-requeue-rejected=false` evita el bucle infinito del "mensaje envenenado", bug real detectado y corregido en las pruebas).
- La instancia en la nube (Railway) corre el broker como servicio Docker `rabbitmq:3.13-management` con consola pública; la instancia local usa `docker compose up -d`.

---

## 9. Observabilidad y Diagnóstico

El proyecto **no incluye** Actuator/Prometheus/Grafana (fuera de alcance). Los medios reales de operación:

- **Banner de arranque** (`InformativoArranque`): imprime panel, Swagger y API según `app.base-url` (una sola variable maestra).
- **Trazas del ciclo de aviso** en el log de la app, con hilos que prueban el desacople: `Evento noticia.creada publicado…` (hilo HTTP `nio-8080-exec-*`) y `Consumido evento de cola…` (hilo `ntContainer#0-*` del listener).
- **Consola de administración de RabbitMQ** (puerto 15672; en la nube expuesta como dominio público): contadores `publish / deliver / ack / ready / consumers` por cola, estado de la DLQ, y posibilidad de publicar mensajes de prueba manualmente.
- **API HTTP de management** para diagnósticos scriptables: `GET /api/queues/%2F/noticias.creada` (usada en la verificación E2E).
- **Logs estructurados por capas**: WARN del productor sin broker, INFO de cada descarga de documentación, stacktraces de conversión fallida hacia la DLQ.

---

## 10. Decisiones de Diseño

Registro completo con contexto/alternativas/consecuencias en [`docs/DECISIONES.md`](DECISIONES.md); resumen de las principales:

### 10.1 Dos `SecurityFilterChain` (API stateless + panel con sesión)
Un solo mecanismo forzaba un mal compromise: JWT para el navegador (logout/CSRF engorrosos) o sesiones para clientes API (imposibles desde Bruno/curl sin fricción). Con cadenas separadas cada frente usa su mecanismo natural; el costo es mantener las dos consistentes (p. ej. permitir Swagger en ambas).

### 10.2 Autorización por verbo HTTP con roles acumulativos
`GET` público (es el contenido del portal), `POST/PUT/DELETE` = OPERADOR/SUPERVISOR/ADMIN, derivados de `admin.nivel` (1/2/3) sin tabla nueva de roles: la matriz es simple, auditable y un cambio de rol es un `UPDATE` de un número. Alternativas (ruta semántica `/api/admin/**`, permisos por recurso) se descartaron por duplicar rutas o sobre-ingeniería.

### 10.3 `CompatiblePasswordEncoder` en lugar de migración big-bang
La tabla `admin` guarda claves del sistema legado como `base64(SHA-256)` (y alguna en claro). Un `BCryptPasswordEncoder` puro habría bloqueado todos los accesos existentes. Se implementó un decorator que verifica bcrypt → legado → texto plano y **re-hashea a bcrypt transparentemente** al primer login. El modo texto plano es un puente a retirar.

### 10.4 Refresh tokens hasheados, rotativos y de un solo uso
El access no se persiste (15 min). El refresh vive en `jwt_refresh_token` como **hash SHA-256** (un volcado de la tabla no entrega credenciales), se invalida al rotar, y su reuso (señal de robo) revoca → 401. `/logout` permite revocación explícita.

### 10.5 Avisos desacoplados con RabbitMQ en vez de `@Async` en proceso
El primer diseño (`@Async` dentro del JVM) perdía los avisos al reiniciar, no reintentaba y no era observable. Con colas durables + reintentos + DLQ el aviso sobrevive, se reintenta y se audita. Trade-off aceptado: un servicio más corriendo (en Docker).

### 10.6 `default-requeue-rejected=false` + DLQ
Bug real detectado en prueba: un mensaje "envenenado" (JSON cuyo `id` no era número) rebotaba infinitamente entre broker y listener. La propiedad hace que, agotados los 3 reintentos, el mensaje se rechace **sin reencolar** y muera ordenadamente en `noticias.creada.dlq`, visible y reproponible.

### 10.7 Datos legados: mojibake y `characterEncoding=UTF-8`
Columnas `latin1` almacenaban bytes UTF-8 crudos (`Ã©`). Se reparó con `UPDATE … CONVERT(CAST(CONVERT(col USING latin1) AS BINARY) USING utf8)` sobre tablas respaldadas previamente, y la URL JDBC lleva `characterEncoding=UTF-8` para que no vuelva a ocurrir.

### 10.8 Saneado XSS defensivo en el service
OWASP java-html-sanitizer aplicado al **escribir** (no al render): cubre todos los caminos de alta (REST y panel), permite HTML controlado del redactor y mantiene la base "suficientemente confiable".

### 10.9 `app.base-url`: una sola variable maestra
Links de mails, banner y reescritura del `baseUrl` de Bruno derivan de una única URL pública (default LAN, override por entorno). `localhost` en artefactos compartidos rompía el acceso desde otras PCs.

### 10.10 DTOs y entidades espejo
La API responde con DTOs (`NoticiaDTO`), nunca con entidades expuestas; los requests usan DTOs de entrada con validación (`NoticiaRequestDTO`). El payload de cola es un POJO mínimo y estable (`NoticiaCreadaEvento`), desacoplado de la entidad.

---

## 11. Guía de Despliegue

### Opción A — Nube (Railway, desde GitHub) — *instancia actual*

Pipeline real en funcionamiento: `git push` → Railway construye con el `Dockerfile` multi-etapa → deploy.

| Servicio en Railway | Imagen/Fuente | Notas |
|---|---|---|
| App | repo GitHub + `Dockerfile` (Maven → `eclipse-temurin:21-jre`) | https://noticias-ine-spring-boot-production.up.railway.app |
| MySQL | servicio oficial `mysql` | red privada; credenciales inyectadas como `MYSQL*` |
| RabbitMQ | imagen `rabbitmq:3.13-management` | consola pública https://rabbitmq-production-0bde49b7.up.railway.app (`ine / IneRabbit2026Local`) |

La app lee `PORT` (puerto asignado por Railway) para `server.port` y las variables `MYSQLHOST/MYSQLPORT/MYSQLDATABASE/MYSQLUSER/MYSQLPASSWORD` para el datasource. Datos de ejemplo: se importa `base-de-datos/ine_demo.sql` (exportado con `SET NAMES utf8mb4`, tabla `admin` con cuentas sintéticas) vía el túnel SSH de la CLI (`railway connect MySQL --tunnel-only`).

Guía paso a paso de esta opción: [`docs/DESPLIEGUE.md`](DESPLIEGUE.md) §8.

### Opción B — Local (desarrollo)

**Prerrequisitos:** JDK 21 · MySQL/MariaDB en 3306 (XAMPP) · Docker Desktop (opcional, para el broker) · SMTP de prueba Papercut en 25 (opcional).

```bash
# 1. Base de datos
mysql -u root < base-de-datos/ine_demo.sql

# 2. Broker de colas
docker compose up -d          # rabbitmq:3.13-management (5672/15672)

# 3. Ejecutar
./mvnw.cmd spring-boot:run    # Windows — o ./mvnw spring-boot:run
```

El banner de arranque muestra las URLs reales. Para compartir en la red LAN: abrir puertos 8080/5672/15672 (`abrir-puerto-firewall.bat` como administrador) y ajustar `APPLICATION_BASE_URL` a la IP del servidor.

### Opción C — JAR en servidor propio

```bash
./mvnw.cmd clean package -DskipTests
java -jar target/demo-0.0.1-SNAPSHOT.jar   # todo se configura por variables de entorno
```

### Credenciales de desarrollo (solo para estas instancias de práctica)

| Usuario | Password | Rol (nivel) |
|---------|----------|-----|
| `admin` | `ClaveAdmin9!` | ADMIN (3) |
| `supervisor` | `ClaveSuper9!` | SUPERVISOR (2) |
| `encuestador` | `ClaveCampo9!` | OPERADOR (1) |

> Para producción real: rotar estas claves, definir `JWT_SECRETO` aleatorio ≥32 bytes, cambiar la contraseña del broker y usar SMTP autenticado (ver §13).

---

## 12. Ejecución de Pruebas

### Suite automatizada

| Clase de test | Tipo | Cobertura |
|--------------|------|-----------|
| `DemoApplicationTests` | `@SpringBootTest` | 1 test — arranca el contexto completo (verifica datasource, seguridad, RabbitConfig y beans al levantar la app) |

Comando:

```powershell
.\mvnw.cmd test
# [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
```

### Verificación manual de punta a punta (protocolo efectivamente ejecutado)

La validación fuerte del proyecto fue E2E contra la app corriendo, usando la colección Bruno (`bruno/`) y `curl`:

| # | Prueba | Resultado observado |
|---|--------|---------------------|
| 1 | Login API `admin/ClaveAdmin9!` → `POST /api/auth/login` | 200 con `accessToken`/`refreshToken` válidos |
| 2 | Matriz de roles: `DELETE` con token OPERADOR vs ADMIN | 403 el primero · 204 el segundo |
| 3 | Rotación de refresh + **reuso** del token viejo | 401 y revocación (anti-replay) |
| 4 | `POST /api/noticias` → ciclo del aviso | logs en hilos distintos: publicado (`nio-8080-exec-*`) → consumido (`ntContainer#0-1`) → aviso; Papercut recibió el mail HTML |
| 5 | Contadores del broker vía management API | `publish=1, deliver=1, ack=1, ready=0, consumers=1` |
| 6 | Mensaje "envenenado" publicado a mano | agotó 3 reintentos y **quedó en `noticias.creada.dlq`** (prueba del fix `default-requeue-rejected=false`) |
| 7 | Swagger con *Authorize* | los requests protegidos exigen Bearer y lo acepta |
| 8 | Descargas del panel | ZIP de documentación (8 entradas) y ZIP Bruno con `baseUrl` reescrito a la instancia que sirve |
| 9 | UTF-8 del dump | import round-trip verificado: acentos correctos (`ó` = un byte latin1), tabla `admin` solo con cuentas sintéticas |
| 10 | Cloud (Railway) | `/login` 200 · cola `consumers=1` · crear noticia mueve `publish/deliver/ack` +1 |

### Estrategia

- **Bruno como suite funcional viva**: la carpeta `bruno/` cubre login/refresh/logout y el CRUD con casos de error (401/403/404) y post-scripts que guardan los tokens en variables de entorno.
- Los tests Slice/Unit del curso (C12) se aplican como ejercicio de ampliación sobre este mismo contrato de endpoints.

---

## 13. Variables de Entorno

Todos los valores tienen default de desarrollo en `application.properties`; producción se configura **sin tocar código**:

| Variable | Descripción | Default |
|---------|-------------|---------|
| `PORT` | Puerto HTTP asignado (Railway la inyecta) | `8080` |
| `APPLICATION_BASE_URL` | URL pública maestra (banner, mails, Bruno) | `http://192.168.31.2:${server.port:8080}` |
| `DB_URL` | JDBC completo (si se fija, gana sobre los MYSQL*) | construido desde MYSQL* |
| `DB_USER` / `DB_PASSWORD` | Credenciales de la base | `root` / *(vacío)* |
| `MYSQLHOST`/`MYSQLPORT`/`MYSQLDATABASE`/`MYSQLUSER`/`MYSQLPASSWORD` | Inyectadas por Railway para su servicio MySQL | `localhost`/`3306`/`ine`/`root`/`` |
| `JWT_SECRETO` | Firma HS256 (≥32 bytes) — **obligatorio rotarlo en producción** | clave de práctica incluida en el repo |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | Broker AMQP | `localhost` : `5672` |
| `RABBITMQ_USER` / `RABBITMQ_PASS` | Credenciales del broker | `ine` / `IneRabbit2026Local` (solo dev) |
| `RABBITMQ_CONSOLA` | URL del botón de consola del dashboard | `http://localhost:15672` |
| `SMTP_HOST` / `SMTP_PORT` | Servidor de correo (dev: Papercut) | `localhost` : `25` |
| `MAIL_ENABLED` | Interruptor del aviso por correo | `true` (en la nube: `false`, sin SMTP) |
| `UPLOAD_DIR` | Directorio de archivos servidos en `/archivos/**` | `./uploads` |
| `UPLOAD_MAX_MB` | Límite de subida multipart | `15` |

> **Dato del repositorio:** el patrón `${VAR:default}` implica que en GitHub solo viven los defaults de práctica. Los secretos reales de la instancia nube (JWT aleatorio, contraseña MySQL generada por Railway) residen únicamente en la pestaña *Variables* del proyecto.

---

*Documentación técnica de la entrega — Curso Desarrollo Backend con Java — Proyecto final: Sistema de Gestión de Noticias INE — Diciembre 2026*
