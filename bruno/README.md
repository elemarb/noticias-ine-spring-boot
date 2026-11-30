# Colección de Bruno - INE Noticias API

Esta carpeta contiene la colección lista para abrirse en el cliente API **Bruno**.

## Cómo conseguirla (2 caminos)

1. **Desde el panel (recomendado)**: abrí el sistema → tarjeta de documentación →
   **"🧪 Descargar Bruno (ZIP)"**. El ZIP ya sale con el `baseUrl` **reescrito a la
   instancia desde la que descargás**: si lo bajás de la nube apunta a
   `https://noticias-ine-spring-boot-production.up.railway.app`; si lo bajás del panel
   local, a la IP de la red. Descomprimí y **"Open Collection"** — no hay que editar nada.
2. **Desde el repositorio**: clonalo y abrí la carpeta `bruno/` (el `baseUrl` del repo
   apunta a la LAN del autor; para otros casos ajustalo como se explica abajo).

## Configuración: `baseUrl` = IP de red del servidor

El endpoint base apunta a la **IP LAN de la máquina que corre la app**
(`http://192.168.31.2:8080`), en las tres capas de configuración de Bruno, para
que la colección funcione igual desde tu PC y desde la de un compañero **sin
seleccionar entornos ni editar nada** (usar `localhost` rompería al compartir,
porque el localhost de cada uno es su propia máquina):

| Capa | Archivo | Cuándo aplica |
|---|---|---|
| Variables de colección | `collection.bru` → bloque `vars` | siempre (la que garantiza la resolución) |
| Entorno "Local" | `environments/Local.bru` | si ese entorno se selecciona en la UI |
| dotenv | `.env` | solo en versiones de Bruno que lo auto-cargan |

```dotenv
baseUrl=http://192.168.31.2:8080
```

- Si tu IP DHCP cambia, actualizar `baseUrl` en `collection.bru`.
- Si cambia el `server.port` de `application.properties`, ajustar el puerto acá también.

### Compartir con un compañero de red

1. Pasale la carpeta `bruno/` y que la abra con **Open Collection**.
2. De tu lado (servidor): app corriendo (`.\mvnw.cmd spring-boot:run`), MySQL de
   XAMPP arriba, y el firewall de Windows permitiendo el puerto 8080 entrante
   (PowerShell como **administrador**):

   ```powershell
   New-NetFirewallRule -DisplayName "Spring Boot 8080 LAN" -Direction Inbound -LocalPort 8080 -Protocol TCP -Action Allow -Profile Any
   ```

## ¿Cómo abrir esta colección en Bruno?

1. Abre la aplicación **Bruno**.
2. En la pantalla principal, haz clic en **"Open Collection"** (Abrir Colección).
3. Selecciona la carpeta:
   `c:\xampp\htdocs\proyecto-spring-boot\bruno`
4. ¡Listo! Verás la colección **"INE Noticias API"** en la barra lateral izquierda.

## Peticiones incluidas:
- **Noticias / Listar Noticias** (`GET {{baseUrl}}/api/noticias`):
  Obtiene la lista de noticias de la tabla `noticias` con los campos `titulo`, `contenido` e `img`.
- **Noticias / Obtener, Crear, Actualizar** (`/api/noticias`, `/api/noticias/{id}`)
- **Noticias / Eliminar Noticia (ADMIN)** (`DELETE /api/noticias/{id}` → 204)

## Autenticación JWT (Clases 09 y 10) — carpeta **Auth**

Ahora la API está protegida por roles. Flujo en Bruno:

1. **Auth / Login** (`POST /api/auth/login`, cuerpo `{"usuario":"admin","password":"***"}`).
   El request guarda automáticamente `accessToken` y `refreshToken` como variables de entorno
   (script post-response), así que basta correrlo primero.
2. Las **lecturas** (`GET`) siguen públicas. Las **escrituras** piden token (los requests
   "Crear/Actualizar" ya usan `Authorization: Bearer {{accessToken}}`):
   - `POST`   → rol **OPERADOR**
   - `PUT`    → rol **SUPERVISOR**
   - `DELETE` → rol **ADMIN**
3. **Auth / Refresh**: canjea el `refreshToken` por tokens nuevos (un solo uso; si lo reusas → 401).
4. **Auth / Logout**: revoca el `refreshToken` (204).

Cuentas de prueba (tabla `admin`): `admin/ClaveAdmin9!` (ADMIN), `supervisor/ClaveSuper9!` (SUPERVISOR),
`encuestador/ClaveCampo9!` (OPERADOR). Ver `src/main/resources/sql/jwt_schema.sql`.

Respuestas: sin token o vencido → **401**; rol insuficiente → **403**.

> El **panel web (plantillas HTML)** se protege aparte con inicio de sesión por formulario (sesión):
> abrí `http://192.168.31.2:8080/` en el navegador y entrá con esas mismas cuentas.

