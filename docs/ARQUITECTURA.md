# Arquitectura del sistema

> Documento técnico de referencia. La narrativa de *cómo se llegó acá* está en
> [`manual/MANUAL-DE-DESARROLLO.pdf`](../manual/MANUAL-DE-DESARROLLO.pdf).

## 1. Vista general

```
                         ┌──────────────────────────────────────────────┐
   Navegador ──────────► │  Spring Boot 4.2 (:8080)                     │
   (panel HTML)  sesión  │                                              │
                         │  Cadena 2: form-login + CSRF                 │
                         │   ├─ web/  HomeController, NoticiaWeb…       │
                         │   └─ templates (motor de plantillas MVC)     │
                         │                                              │
   Bruno/curl ──── Bearer │  Cadena 1: STATELESS + JwtAuthFilter         │
   Swagger UI            │   ├─ controller/ AuthController, Noticia…    │
                         │   └─ springdoc (Swagger/OpenAPI)             │
                         │                                              │
                         │        service/  ← ÚNICA capa que conoce     │
                         │                    repositories              │
                         └───────┬──────────────┬───────────────┬───────┘
                                 ▼              ▼               ▼
                        ┌────────────┐  ┌─────────────┐  ┌──────────────────┐
                        │ MySQL/Maria│  │  RabbitMQ   │  │ SMTP (Papercut   │
                        │ DB 3306    │  │  Docker     │  │ o real) :25      │
                        └────────────┘  │ :5672       │  └──────────────────┘
                                        └──────┬──────┘
                                               │ noticias.creada
                                               ▼
                                        listener/NoticiaAvisoListener
                                        (reintenta x3 → DLQ si falla)
```

Dos frentes sobre el mismo dominio:

- **API REST** (`/api/**`): consumidores programas (sitio público, Bruno, integraciones).
- **Panel MVC** (resto de URLs): personas administrando contenido desde el navegador.

Ambos convergen en la capa de servicio: la lógica de negocio, el saneado y el disparo
de eventos vive **una sola vez** en `service/` (un alta de noticia desde cualquier
frente produce exactamente los mismos efectos).

## 2. Capas y paquetes

| Capa | Paquete | Responsabilidad |
|---|---|---|
| Presentación web | `controller/` | HTTP JSON: `AuthController` (login/refresh/logout), `NoticiaController` (CRUD, anotaciones OpenAPI + `@PreAuthorize`) |
| Presentación panel | `web/` | MVC: `HomeController` (dashboard), `NoticiaWebController` (ABM con formularios), `DescargaManualController` (documentación ZIP), `WebExceptionHandler` |
| Seguridad | `security/` | `SeguridadConfig` (2 filter chains), `JwtService`, `JwtAuthFilter`, `RefreshTokenService`, `UsuarioDetailsService`, `CompatiblePasswordEncoder` |
| Negocio | `service/` | `NoticiaService` (CRUD + saneado + orden), `NoticiaEventosService` (producer), `MailService` (envío HTML) |
| Mensajería | `listener/` | `NoticiaAvisoListener` (`@RabbitListener`: consume `noticias.creada` → mail) |
| Persistencia | `repository/` + `model/` | Spring Data JPA; entidades espejo de tablas legadas |
| Contratos | `dto/` | `NoticiaRequestDTO` (validación), `NoticiaDTO`, `TokenDTO`, `CredencialesDTO`, `NoticiaCreadaEvento` (payload de cola) |
| Infraestructura | `config/` | `RabbitConfig` (topología), `SwaggerConfig`, `ConfiguracionRecursos` (`/archivos/**`), `InformativoArranque` (banner) |
| Transversal | `exception/`, `util/` | `GlobalExceptionHandler` (ProblemDetail-like), `SanitizadorHtml` (OWASP) |

Regla de dependencias: `controller|web → service → repository → model`. Nada salta capas;
ningún template ve SQL; ningún repository ve HTTP.

## 3. Modelo de datos (MySQL legado, `ddl-auto=none`)

| Tabla | Claves | Notas |
|---|---|---|
| `noticias` | `id` AUTO_INCREMENT; texto: `titulo`, `texto`, `contenido`; multimedia: `img`, `archivo`, `enlace`; estado: `sw` (visible), `band`, `carpeta`, `etiq`, `ods`, `odsnew`, `ende`; `fecha` | Espejo exacto del sitio legado; el listado ordena `id DESC` |
| `admin` | `usuario`, `pass`, `nivel` (1/2/3), `sw`, `active`, `nombre`, `apellido`, `correo` | Tabla histórica de usuarios del sistema viejo; `pass` = base64(SHA-256) |
| `jwt_refresh_token` | `token_hash` (SHA-256 del token), `username`, `vence`, `usado`, `creado_en` | La única tabla nueva; el access token no se persiste (stateless) |

Decisiones de datos relevantes (ver [DECISIONES.md](DECISIONES.md)):
passwords legados compatibles, perfiles `sw/active != 1` deshabilitados, reparación de
mojibake latin1↔utf8 y `characterEncoding=UTF-8` en la URL JDBC.

## 4. Seguridad: dos cadenas, un dominio

| | Cadena 1 — API | Cadena 2 — Panel |
|---|---|---|
| Matcher | `/api/**` | resto de URLs |
| Sesión | `STATELESS` (sin cookie) | `IF_REQUIRED` (JSESSIONID) |
| CSRF | deshabilitado | **habilitado** (los POST del panel lo envían) |
| Credencial | `Authorization: Bearer <JWT>` | form-login `/login` (plantilla propia) |
| Autorización | GET público; POST `OPERADOR`; PUT `SUPERVISOR`; DELETE `ADMIN` | autenticado; eliminar solo `ADMIN` |
| Errores | JSON 401/403 estilo ProblemDetail | redirect a `/login?error` |
| Extras | CORS a orígenes locales; `/api/auth/**`, Swagger y `/error` permitidos | Swagger también permitido (no matchea `/api/**`) |

**Ciclo del token** (`AuthController`):
`POST /api/auth/login` → access (900 s, firmado HS256 con `JWT_SECRETO`) + refresh
(7 días, se guarda **hasheado** y de un solo uso). `POST /api/auth/refresh` rotativa:
el viejo queda marcado `usado`; reutilizarlo revoca y devuelve 401. `POST /api/auth/logout`
revoca el refresh vigente.

**Roles desde el legado**: `nivel` 1 = OPERADOR; 2 = incluye SUPERVISOR; 3 = incluye ADMIN
(cumulativos). `UsuarioDetailsService` también rechaza cuentas con `sw`/`active` distintos de 1.

## 5. Mensajería (RabbitMQ)

Topología declarada al arrancar en `config/RabbitConfig`:

```
productor                          broker                            consumidor
NoticiaEventosService   ──►  noticias.exchange (direct)
  routingKey                 ├─ "noticia.creada" ──► noticias.creada ──► @RabbitListener
  "noticia.creada"           │                          │ (3 reintentos, backoff x2,
                             │                          │  requeue=NO al agotar)
                             └─ noticias.dlx (direct) ──► noticias.creada.dlq
                                  routingKey "muerto"        (auditoría manual)
```

- Payload **JSON** (`Jackson2JsonMessageConverter`): legible en la consola 15672,
  acoplado al DTO `NoticiaCreadaEvento` (id, titulo, fecha), no a la entidad.
- El listener **recarga la noticia desde MySQL** (fuente de verdad): si la borraron
  entre el evento y el consumo, hace ack y no avisa.
- Colas y exchanges **durables**; el producer está en try/catch: sin broker la
  operación principal (crear noticia) se completa igual.
- Fiabilidad: `retry.max-attempts=3`, `multiplier=2.0` y
  `default-requeue-rejected=false` — sin esta última, un mensaje "envenenado"
  rebotaría para siempre en vez de morir en la DLQ.

## 6. Correo de aviso

`MailService` arma el cuerpo con una **plantilla HTML del motor del panel**
(`templates/emails/noticia-creada.html`, CSS inline porque los clientes de mail ignoran
hojas externas) y envía vía `JavaMailSender`. El link "Ver en el panel" usa
`app.base-url` (una sola variable maestra para todos los links salientes).
En desarrollo el destinatario real es **Papercut SMTP** (intercepta :25 y muestra la
bandeja, sin salida a internet).

## 7. Distribución del proyecto

- **Código:** el proyecto se distribuye como **repositorio Git** (este README + `docs/`).
- **Documentación:** `GET /manual` sirve el manual HTML desde disco y
  `GET /manual/descargar` arma en vivo un ZIP con el PDF del manual, la guía
  `PARA-COMPANEROS.md`, la colección Bruno (README), el `sql/jwt_schema.sql`
  y los `docs/*.md` — generado sobre `response.getOutputStream()` (streaming, sin
  archivo temporal), accesible solo con sesión del panel.

## 8. Observabilidad operativa

- Banner de arranque (`InformativoArranque`) imprime las URLs reales según `app.base-url`.
- Logs de ciclo de vida del aviso: publicado (hilo HTTP) → consumido (hilo
  `ntContainer#0-1`) → enviado, visibles en consola.
- Métricas de colas: contadores publish/deliver/ack/ready por cola desde la API de
  management (`:15672/api/queues/%2F/<cola>`).
