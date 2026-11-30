# Proyecto Spring Boot — Noticias INE (guía para correrlo en tu PC)

Este ZIP contiene el código fuente completo, la colección de Bruno y un dump de
la base de datos de demostración. Al descomprimirlo y ejecutarlo tendrás:

- **Panel administrativo de plantillas HTML** (CRUD de noticias con editor WYSIWYG,
  saneado OWASP, subida de archivos y autenticación por sesión)
- **API REST + Swagger** protegida con **JWT y roles** (Clases 09/10 del curso)

## Requisitos

| Requisito | Versión | Nota |
|---|---|---|
| JDK | 21 | `java -version` |
| Maven | no hace falta | el proyecto trae wrapper (`mvnw.cmd`) |
| MySQL/MariaDB | XAMPP sirve | puerto 3306 |
| Docker Desktop | opcional | solo para las colas RabbitMQ (paso 3) |

## Pasos (Windows + XAMPP)

1. **Descomprimí** el ZIP en una carpeta corta, p. ej. `C:\dev\proyecto-spring-boot`.
2. Levantá **Apache/MariaDB** desde el panel de XAMPP (solo hace falta MySQL).
3. **Importá la base demo** (abre PowerShell en la carpeta del proyecto):
   ```powershell
   C:\xampp\mysql\bin\mysql.exe -e "CREATE DATABASE IF NOT EXISTS ine"
   C:\xampp\mysql\bin\mysql.exe -u root ine -e "source base-de-datos/ine_demo.sql"
   ```
   (Si tu MySQL tiene contraseña: agregá `-u root -p` y ajustá `DB_USER`/`DB_PASSWORD`.)
4. **Colas (opcional, para los avisos por correo):** con Docker Desktop abierto,
   desde la carpeta del proyecto:
   ```powershell
   docker compose up -d      # levanta rabbitmq (AMQP 5672, consola http://localhost:15672)
   ```
   Credenciales: `ine / IneRabbit2026Local`. Sin esto la app anda igual, solo que
   los avisos no se procesan (el producer avisa en el log y sigue).
5. **Ejecutá** la app:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
6. Abrí el navegador en **http://localhost:8080/** → vas a ver el login.

## Cuentas de prueba (tabla `admin`)

| Usuario | Clave | Rol (nivel) |
|---|---|---|
| `admin` | `ClaveAdmin9!` | ADMIN (3) — puede crear, editar y **eliminar** |
| `supervisor` | `ClaveSuper9!` | SUPERVISOR (2) — crea y edita |
| `encuestador` | `ClaveCampo9!` | OPERADOR (1) — solo crea |

Las claves están hasheadas (formato legado base64-SHA256 de la tabla `admin`).

## URLs útiles

| URL | Qué es |
|---|---|
| `/` | Panel (login por formulario/sesión) |
| `/noticias` | CRUD de noticias (editor de texto para web) |
| `/api/noticias` | API JSON (lecturas públicas; escrituras con JWT) |
| `/swagger-ui.html` | Swagger: probá `POST /api/auth/login` y los roles |
| carpeta `bruno/` | Abrila con Bruno: ya apunta a `http://192.168.31.2:8080`; cambiá `baseUrl` en `collection.bru` a tu `localhost` si lo corres en tu PC |

## Mapa del código (para leerlo en orden)

```
src/main/java/com/example/demo/
 ├── model/          Entidades JPA (Noticia, Usuario, RefreshToken)
 ├── repository/     Spring Data (queries derivadas)
 ├── service/        Lógica de negocio + saneado OWASP + archivos subidos
 ├── controller/     API REST JSON (/api/**)   ← auth JWT (AuthController)
 ├── web/            Controladores motor de plantillas (panel con sesión)
 ├── security/       Spring Security: cadenas, JwtService, JwtAuthFilter
 ├── config/         Banner de arranque y /archivos/** estáticos
 └── util/           SanitizadorHtml (OWASP)
src/main/resources/
 ├── application.properties  (puerto, BD, JWT, subida de archivos)
 ├── templates/              (plantillas HTML + fragments/plantilla.html)
 ├── static/css|js           (estilos, editor Trix)
 └── sql/jwt_schema.sql      (tabla jwt_refresh_token + seeds)
```

## Variables de entorno opcionales

`DB_URL`, `DB_USER`, `DB_PASSWORD` (base de datos), `JWT_SECRETO` (firma de tokens)
y `APPLICATION_BASE_URL` (URL mostrada al arrancar). En desarrollo no hace falta
definir ninguna: toman los valores por defecto de `application.properties`.

## Si algo no arranca

- `Communications link failure` → MariaDB de XAMPP está caído (levantalo).
- `Access denied for user 'root'` → tu MySQL tiene contraseña: fijá `DB_PASSWORD`.
- Tabla `jwt_refresh_token` no existe → ejecutá el `CREATE TABLE` de
  `src/main/resources/sql/jwt_schema.sql`.
- El aviso de correo no llega → verificá `docker ps` (rabbitmq arriba) y mirá la
  cola `noticias.creada.dlq` en http://localhost:15672 ; para probar sin broker
  basta con crear la noticia (se guarda igual, solo no sale el aviso).
