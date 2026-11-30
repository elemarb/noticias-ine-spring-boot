# Guía de despliegue

Tres escenarios: **desarrollo local**, **compartir en la LAN** y **producción**.
La verificación paso a paso sirve para los tres.

## 0. Requisitos

| Componente | Mínimo | Nota |
|---|---|---|
| JDK | 21 | `java -version`; Maven NO hace falta (wrapper `mvnw.cmd`) |
| MySQL / MariaDB | 5.5+ / 10.x | XAMPP sirve; puerto 3306 |
| Docker Desktop | — | solo para RabbitMQ (opcional: sin broker la app anda, no salen avisos) |
| SMTP de prueba | — | [Papercut](https://papercut.codeplex.com) escucha :25 y muestra los mails sin enviarlos |

## 1. Base de datos

```sql
-- crear esquema (solo la primera vez)
CREATE DATABASE IF NOT EXISTS ine CHARACTER SET utf8mb4;

-- Option A: datos de ejemplo completos
--   mysql -u root < base-de-datos/ine_demo.sql
-- Option B: solo tablas mínimas (espejo del legado + JWT)
--   ejecutá los CREATE TABLE de base-de-datos/ine_demo.sql
--   y los de src/main/resources/sql/jwt_schema.sql
```

Verificación: `mysql -u root -e "SHOW TABLES FROM ine"` → debe listar `noticias`,
`admin` y `jwt_refresh_token`.

Cuentas de desarrollo incluidas: `admin / ClaveAdmin9!` (ADMIN),
`supervisor / ClaveSuper9!`, `encuestador / ClaveCampo9!` (hash legado
base64(SHA-256); el login las re-hashea a bcrypt automáticamente).

> 🔒 **Nota:** el `ine_demo.sql` versionado trae la tabla `admin` **saneada** — solo
> esas 3 cuentas sintéticas (`@ine.example`, cédulas y teléfonos falsos). Un dump de
> producción con usuarios reales nunca debe ir al repositorio.

## 2. RabbitMQ (opcional, para los avisos por correo)

```powershell
docker compose up -d          # levanta rabbitmq 3.13-management
docker ps --filter name=ine-rabbitmq
```

- AMQP: `localhost:5672` — consola web: `http://localhost:15672`
- Credenciales: `ine / IneRabbit2026Local` (cambiables por `RABBITMQ_USER/RABBITMQ_PASS`
  y editando `docker-compose.yml`)
- Las colas/exchanges se auto-declaran al arrancar la app (no hay que crear nada a mano)
- Si el contenedor ya existía de antes pero está detenido (ej. tras reiniciar la PC):
  `docker start ine-rabbitmq`

## 3. Ejecutar

```powershell
.\mvnw.cmd spring-boot:run
```

Al arrancar, el banner muestra las URLs reales según `app.base-url`.

## 4. Verificación (checklist)

1. `GET http://localhost:8080/login` → 200 y formulario.
2. Login panel → dashboard con listado de noticias (orden: más nuevas primero).
3. Login API (Bruno o curl):

   ```bash
   curl -s -X POST http://localhost:8080/api/auth/login ^
     -H "Content-Type: application/json" ^
     -d "{\"usuario\":\"admin\",\"password\":\"ClaveAdmin9!\"}"
   # -> {"accessToken":"eyJ...", "refreshToken":"...", ...}
   ```

4. `GET /api/noticias` sin token → 200 (lectura pública).
5. `POST /api/noticias` con token de OPERADOR → 201; con token de ADMIN en DELETE → 204.
6. **Ciclo del aviso** (necesita RabbitMQ + SMTP): crear noticia → en el log deben
   aparecer, en este orden y en hilos distintos:
   - `Evento noticia.creada publicado ...` (hilo `nio-8080-exec-*`)
   - `Consumido evento de cola: id=...` (hilo `ntContainer#0-1`)
   - `Aviso por correo enviado a prensa@ine.gov.py ...`
   Papercut muestra el mail; en la consola Rabbit la cola `noticias.creada` queda
   `ready=0` y la DLQ vacía.

## 5. Compartir en la LAN (otra PC de la misma red)

1. Averiguar la IP del servidor: `ipconfig` (interfaz activa — ej. `192.168.31.2`).
2. Fijarla como base de links (ya es el default, pero si cambia):
   variable de entorno `APPLICATION_BASE_URL=http://<IP>:8080` antes de arrancar.
3. Abrir puertos en el firewall de Windows (**una sola vez**, como admin):
   ejecutar `abrir-puerto-firewall.bat` y aceptar el UAC
   (o a mano: `netsh advfirewall firewall add rule name="Spring Boot 8080 LAN" dir=in action=allow protocol=tcp localport=8080 profile=any`
   y análogas para `5672`/`15672` si otros equipos usarán el broker).
4. Desde el cliente probar `http://<IP>:8080/swagger-ui.html`; la colección Bruno del
   repo ya apunta a una IP LAN (`bruno/.env` → ajustar `baseUrl` a la IP del servidor).

## 6. Producción

### 6.1 Empaquetar y ejecutar

```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target\demo-0.0.1-SNAPSHOT.jar
```

Idealmente como servicio (NSSM/systemd) con variables de entorno definidas a nivel sistema.

### 6.2 Variables obligatorias de entorno (sin tocar código)

| Variable | Valor de producción |
|---|---|
| `JWT_SECRETO` | aleatorio ≥32 bytes (p. ej. `[Convert]::ToBase64String((1..48 | %{Get-Random 256}))`); **rotarlo invalida tokens vigentes** |
| `DB_URL/DB_USER/DB_PASSWORD` | servidor de BD dedicado, usuario de servicio (no root), contraseña fuerte |
| `RABBITMQ_HOST/USER/PASS` | broker propio; **cambiar `IneRabbit2026Local`**; considerar replicar/backup del volumen |
| `SMTP_HOST/PORT` | SMTP real; si exige auth, extender `spring.mail.username/password/properties.mail.smtp.auth=true` |
| `APPLICATION_BASE_URL` | dominio público del portal |
| `server.port` / reverse proxy | dejar 8080 privado y exponer por HTTPS (nginx/IIS) |

### 6.3 Higiene

- Eliminar/renomar cuentas de prueba de la tabla `admin` (y cualquier `sw/active != 1`).
- `spring.thymeleaf.cache=true` (en producción; en dev está en false para hot-reload).
- Log level: `INFO` en root; el ciclo de avisos deja trazas útiles en consola/archivo.
- Monitorear la DLQ `noticias.creada.dlq` (mensajes ahí = avisos que no se enviaron;
  se pueden reproponer desde la consola o con el API de management).
- Backup: `mysqldump` regular + snapshot del volumen `ine_rabbitmq_data`.

## 7. Problemas frecuentes

| Síntoma | Causa probable | Fix |
|---|---|---|
| El equipo vecino no llega a :8080 | firewall de Windows | `abrir-puerto-firewall.bat` (o regla manual arriba) |
| `Communications link failure` al arrancar | MySQL apagado (XAMPP no autostart) | iniciar mysqld / panel XAMPP |
| `Connection refused: localhost/5672` al crear noticia | RabbitMQ caído | `docker start ine-rabbitmq` o `docker compose up -d` |
| Conflicto de nombre `/ine-rabbitmq already in use` | contenedor existe pero detenido | `docker start ine-rabbitmq` (no volver a crearlo) |
| La noticia se crea pero no llega el mail | broker caído, SMTP caído o mensaje en DLQ | checklist §4.6; ver DLQ en :15672 |
| Acentos como `Ã©` | datos mojibake / JDBC sin encoding | ADR-11 de [DECISIONES.md](DECISIONES.md); verificar `characterEncoding=UTF-8` en `spring.datasource.url` |
| 401 en todo | token vencido (900 s) | re-run del Login en Bruno (el script re-nueva variables) |
| `Port 8080 already in use` | JVM huérfana | `Get-NetTCPConnection -LocalPort 8080` → matar PID, o otro `server.port` |
| App "cuelga y revive" al editar código | hot-reload de devtools | normal en dev; en producción el jar no incluye devtools |

## 8. Despliegue en la nube: Railway (GitHub → build automático → URL pública)

Pipeline: cada `git push` a `main` → Railway reconstruye y redepliega solo.
Requiere cuenta en **railway.app** (se entra con GitHub) y un plan activo
(el mínimo cobra por uso real; la app es chica).

### 8.1 Conectar el repositorio

1. railway.app → **New Project** → **Deploy from GitHub repo** →
   seleccionar `elemarb/noticias-ine-spring-boot`
   (si aparece el botón, instalar la app "Railway" en el repo — es el permiso de lectura).
2. Railway detecta el **`Dockerfile`** de la raíz y compila con él:
   etapa 1 `maven package`, etapa 2 imagen final solo JRE 21.
3. Esperar el build (~2–4 min la primera vez, cachea dependencias después).

### 8.2 Base de datos (servicio MySQL de Railway)

1. En el lienzo del proyecto: **+** → **Database** → **MySQL** (oficial).
2. No hay que armar `DB_URL`: `application.properties` ya lee las variables
   `MYSQLHOST / MYSQLPORT / MYSQLDATABASE / MYSQLUSER / MYSQLPASSWORD`
   que Railway inyecta a los servicios del proyecto.
3. La base nace **vacía** — importar `base-de-datos/ine_demo.sql` (tablas + datos):
   - MySQL service → **Settings → Networking → Public Networking → Generate TCP proxy** (temporal).
   - Desde tu PC (con el cliente mysql de XAMPP):
     ```powershell
     C:\xampp\mysql\bin\mysql.exe --host=<host-publico> --port=<puerto> --user=root --password="<MYSQLPASSWORD>" <base> -e "source base-de-datos/ine_demo.sql"
     ```
     (los valores exactos están en la pestaña **Variables** del servicio MySQL)
   - **Desactivar el proxy público** al terminar (volver a red privada).

### 8.3 Variables del servicio app (tab Variables)

| Variable | Valor |
|---|---|
| `JWT_SECRETO` | aleatorio ≥32 bytes — **distinto al de desarrollo**, así un token de un ambiente no sirve en el otro |
| `APPLICATION_BASE_URL` | `https://<dominio>` (el del paso 8.4) |
| `MAIL_ENABLED` | `false` (no hay SMTP; el aviso por correo queda solo local) |

### 8.4 URL pública y verificación

App service → **Settings → Networking → Generate Domain** (tipo
`<nombre>.up.railway.app`). Verificar:

- `https://<dominio>/login` → 200 y formulario, login `admin / ClaveAdmin9!`
  → dashboard con datos del dump.
- `https://<dominio>/api/noticias` → JSON público (orden `id DESC`).
- `POST` una noticia desde Swagger/Bruno → 201 y figura al recargar.
  (Ojo: el firewall del navegador mixto — si Bruno usa `http://`, cambialo a `https://`.)
- Del propio dashboard se descargan **Documentación (ZIP)** y **Bruno (ZIP)** — este
  último con `baseUrl` reescrito automáticamente a la URL de la nube. Y el botón
  **Consola RabbitMQ** lleva directo al management de colas.

### 8.5 RabbitMQ en la nube (DEPLEGADO)

El broker también corre en Railway, como servicio desde imagen **`rabbitmq:3.13-management`**:
- **AMQP interno**: `rabbitmq.railway.internal:5672` (la app lo lee vía `RABBITMQ_HOST/PORT`).
- **Consola web pública**: `https://rabbitmq-production-0bde49b7.up.railway.app` → login
  `ine / IneRabbit2026Local`. Desde ahí se ven en vivo las colas `noticias.creada` y
  `noticias.creada.dlq`, los contadores publish/deliver/ack y el exchange `noticias.exchange`
  (todo se auto-declara al arrancar la app, como en local).
- **Ciclo verificado**: `POST /api/noticias` → `201`; la management API reporta
  `consumers=1, publish=1, deliver=1, ack=1, ready=0` y DLQ vacía.

**Aviso por correo**: para que la cola se comporte limpio en la demo, `MAIL_ENABLED=false`
en Railway (no hay SMTP configurado ahí). El mensaje **sí** se publica y se consume (eso es
lo que demuestra RabbitMQ); solo se omite el envío final del mail. Si algún día se quiere el
correo real en la nube, hay que definir un SMTP (`SMTP_HOST/PORT/USER/PASS`) y poner
`MAIL_ENABLED=true`; un fallo de envío mandaría el mensaje a la DLQ tras 3 reintentos.

- El puerto HTTP de la app lo fija Railway con `PORT` (la app hace `server.port=${PORT:8080}`).
- `uploads/` en la nube es efímero (se pierde al redeploy): las imágenes de noticias son
  URLs externas, así que no afecta.
- Costo: app + RabbitMQ + MySQL corren; con el plan básico/trial es uso medido.
  **Nota trial**: limita conexiones públicas simultáneas (~5); para el caso (lo ve una sola
  persona) alcanza, pero si se usa en vivo hay que pasar al plan Hobby (USD 5/mes).
