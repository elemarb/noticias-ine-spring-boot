# Decisiones de diseño (ADRs)

Registro del *por qué* de las decisiones no triviales. Formato: contexto → decisión →
alternativas descartadas → consecuencias.

---

## ADR-01 · API sin estado con JWT y panel con sesión (dos filter chains)

**Contexto.** El proyecto tiene dos clientes muy distintos: programas que consumen JSON
(sitio público, Bruno, integraciones) y humanos usando el panel administrativo.
Spring Boot aplica por defecto una única cadena de seguridad.

**Decisión.** `SeguridadConfig` declara dos `SecurityFilterChain` con `@Order`:
`/api/**` es `STATELESS` (JWT bearer, CSRF off) y el resto usa form-login clásico con
sesión + CSRF. El filtro JWT corre antes de `UsernamePasswordAuthenticationFilter`.

**Alternativas.**
- *Una sola cadena con sesión para todo* → los clientes API dependerían de cookies;
  imposible desde Bruno/curl sin fricción y con CSRF engorroso. Descartada.
- *JWT también en el panel* → complejidad enorme para nada (logout, CSRF, expiración en
  un formulario server-side). Descartada.

**Consecuencias.** Cada frente usa su mecanismo natural; el costo es mantener dos cadenas
consistentes (p. ej. permitir Swagger en ambas porque `/swagger-ui/**` no matchea `/api/**`).

## ADR-02 · Autorización por verbo HTTP, roles cumulativos desde el legado

**Decisión.** En la API: GET público (es el contenido del sitio), POST `OPERADOR`,
PUT `SUPERVISOR`, DELETE `ADMIN`. La tabla legada `admin.nivel` (1/2/3) se traduce a roles
**acumulativos**: nivel 2 implica 1 y 2; nivel 3 implica los tres.

**Alternativas.** URL-semántica (`/api/admin/**`) → duplicaba rutas y rompía REST.
Permisos granulares por recurso → sobre-ingeniería para el alcance.

**Consecuencias.** Matriz simple y auditable; un cambio de rol es un UPDATE de un número.

## ADR-03 · Codificador de passwords "compatible" (no migración big-bang)

**Contexto.** La base es de un sistema PHP antiguo: las claves están como
`base64(SHA-256)` y alguna en texto plano. BCrypt puro bloquearía los logins existentes.

**Decisión.** `CompatiblePasswordEncoder` (decorator de `PasswordEncoder`): verifica
bcrypt → legacy (base64 sha256) → plaintext; y **rehashea a bcrypt** transparentemente
cuando un login legacy tiene éxito.

**Alternativas.** Forzar reset de todas las claves → operativo inviable; migración por
script único con contraseña en claro → imposible (hash no reversible).

**Consecuencias.** Convivencia inmediata y migración progresiva. Riesgo aceptado:
el modo plaintext existe solo como puente; debe retirarse cuando no queden filas así.

## ADR-04 · Refresh tokens: rotativos, hasheados, de un solo uso y revocables

**Decisión.** El access JWT no se persiste (15 min). El refresh vive en
`jwt_refresh_token` guardado como **SHA-256** (si filtraran la tabla, no sirve como
credencial), marcado `usado` al rotar; la reutilización de uno viejo revoca y devuelve 401;
`/logout` revoca explícitamente.

**Alternativas.** Access de larga duración sin refresh → ventana de robo enorme.
Tokens opacos en memoria → se pierden al reiniciar y no auditables.

**Consecuencias.** Detectamos "token replay" gratis. La tabla fue la única adición de
esquema requerida (`base-de-datos` + `sql/jwt_schema.sql` para instalar sobre bases viejas).

## ADR-05 · Avisos desacoplados con RabbitMQ (en lugar de `@Async` en proceso)

**Contexto.** Primero, el correo de aviso se enviaba "fire-and-forget" con `@Async`
dentro del proceso. Eso no sobrevive reinicios, no reintenta y no es observable.

**Decisión.** Publicar `noticia.creada` en un exchange direct y consumirla desde un
`@RabbitListener` con reintentos. El HTTP responde apenas persiste la noticia.

**Alternativas.**
- *`@Async` (la que teníamos)* → mensajes en memoria: se pierden con el JVM. Descartada.
- *Tabla "cola" en MySQL con polling* → funciona sin infra extra pero acopla carga y
  reintenta "a mano". Descartada para este caso (RabbitMQ es parte del alcance del curso).
- *ActiveMQ embebido* → sin servidor separado, pero menos ecosistema/docencia.

**Consecuencias.** El aviso es durable y auditable (contadores en la consola). Costo:
otro servicio corriendo (ver ADR-06) y más piezas (DTO de evento, config de topología).

> ⚠️ **Trampa real de Spring Boot 4**: el `spring-boot-starter-amqp` clásico ya **no** trae
> el soporte de `RabbitTemplate`/`@RabbitListener` (solo el cliente AMQP nuevo). El starter
> correcto para el API de colas de siempre es **`spring-boot-starter-rabbitmq`**.
> Usar el equivocado compila pero revienta al arrancar (bean `ConnectionFactory` ausente).

## ADR-06 · Broker en Docker, no instalado nativo

**Decisión.** RabbitMQ corre como contenedor (`docker-compose.yml`, imagen
`rabbitmq:3.13-management`, volumen `ine_rabbitmq_data`).

**Alternativas.** Instalador Windows → obliga a tener Erlang/OTP en versión compatible,
servicios y desinstaladores; fricción alta y sin reproducibilidad. CloudAMQP → mensajes
fuera de la red. Embebible → incompatible con ADR-05.

**Consecuencias.** Setup en un comando, versión fijada, limpia. El proyecto funciona sin
el broker (el producer captura la excepción y loguea): degradación amable.

## ADR-07 · Reintentos + DLQ con `default-requeue-rejected=false`

**Decisión.** 3 intentos con backoff exponencial (`2s ×2`) por mensaje; agotados, se
rechaza **sin reencolar** para que el broker lo enrute a `noticias.creada.dlq` vía
`noticias.dlx`.

**Contexto (bug real detectado en prueba).** Con el default (`requeue=true`), un mensaje
"envenenado" —p. ej. un JSON cuyo `id` no es número, que el converter nunca podrá
materializar— rebotaba infinitamente entre broker y listener. El fix exacto fue la
propiedad mencionada.

**Consecuencias.** Fallo transitorio (SMTP caído) → reintenta y sana. Fallo permanente
(payload inválido) → muere en la DLQ, visible y reproposable manualmente. La DLQ vacía es
parte del chequeo de salud.

## ADR-08 · Plantillas HTML también para el cuerpo del correo

**Decisión.** El mail de aviso reutiliza el motor de plantillas del server con
`templates/emails/noticia-creada.html` y CSS **inline** (los clientes de mail ignoran
hojas externas).

**Alternativas.** String concat en Java → frágil y sin diseño; enviar texto plano →
pobre UX.

**Consecuencias.** Un solo lenguaje de plantilla en todo el proyecto; el cuerpo del mail
se edita como cualquier página.

## ADR-09 · `app.base-url`: una variable maestra para todos los links salientes

**Decisión.** Los links del mail y del banner derivan de `app.base-url`
(default: IP LAN del servidor; override por `APPLICATION_BASE_URL`).

**Contexto.** Usar `localhost` en artefactos compartidos (mails, colección Bruno)
rompía el acceso desde otras PCs de la red.

**Consecuencias.** Cambiar de entorno es una variable; compartir la app en LAN es solo
apuntar esa IP (y abrir firewall).

## ADR-10 · Saneado HTML defensivo en la capa de servicio

**Decisión.** `SanitizadorHtml` (OWASP java-html-sanitizer) limpia título/contenido
**al escribir** en `NoticiaService`, cubriendo API y panel por igual.

**Alternativas.** Escapar todo al render → rompería el HTML rico legítimo del redactor;
saneado en el controller → dejaría abiertos otros caminos de escritura (import, scripts).

**Consecuencias.** La base queda "suficientemente confiable"; el render puede mostrar
HTML controlado. Defense en profundidad: el panel además exige sesión+CSRF para escribir.

## ADR-11 · Reparación de mojibake sobre columnas latin1 (dato no negociable)

**Contexto.** Datos históricos UTF-8 guardados como bytes crudos en columnas latin1:
aparecían como `Ã©`/`Â±` en todos los frentes.

**Decisión.** UPDATE masivo `CONVERT(CAST(CONVERT(col USING latin1) AS BINARY) USING utf8)`
con **tablas de backup previas** (`CREATE TABLE ... LIKE` + INSERT), más
`characterEncoding=UTF-8` en la URL JDBC para que no vuelva a ocurrir.

**Consecuencias.** Acentos correctos en panel, API y mails, conservando el contenido.
Procedimiento documentado en el manual porque es irrepetible-ante-dudas: requiere backup.

## ADR-12 · Orden de listado por `id DESC`

**Decisión.** Todas las listas (API y panel) ordenan de mayor a menor ID.

**Por qué.** En el negocio, "más nuevo primero" sin fecha indexada confiable; el ID
autonumerado es proxy monotónico del tiempo de alta y coincide con el criterio del
sistema legado. Costo: cero (PK indexada).

## ADR-13 · Distribución del código vía repositorio Git (el ZIP queda solo para documentación)

**Contexto.** Inicialmente no había CI/CD ni control de versiones: la entrega se resolvió
con endpoints que generaban ZIPs al vuelo (código y manual) desde el propio panel.

**Decisión.** El **código** ahora se distribuye exclusivamente como repositorio Git
(público en GitHub, con README y `docs/`); se eliminó el endpoint de descarga del proyecto.
El **ZIP** sobrevive solo para la documentación: PDF del manual + guía + Bruno + SQL + `docs/*.md`.

**Alternativas.**
- *Mantener ambos canales* → dos fuentes de verdad del código que pueden divergir. Descartada.
- *ZIP con filtro de rutas "a compartir"* → resolvía la entrega sin Git, pero copiaba
  subconjuntos del árbol a mano: frágil y opaco. Superada por el repo.

**Consecuencias.** Versionado real (historial, issues, PRs), trazabilidad y reuso ajenos
sin descomprimir nada. Menos superficie de código: desaparece el controller de descarga
del proyecto (y con él, la lógica de filtrado de rutas).
