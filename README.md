# Sistema de Gestión de Noticias — INE (Spring Boot)

Aplicación web para administrar las noticias del portal de una institución estadística:
**API REST documentada + panel administrativo + avisos por correo desacoplados con colas de mensajes**.

Proyecto didáctico-funcional construido sobre el curso de Spring Boot (clases C01–C14),
adaptado a una base de datos legada en MySQL con usuarios y contenido reales.

> Java 21 · Spring Boot 4.2 · MySQL/MariaDB · Spring Security + JWT · RabbitMQ · Swagger/OpenAPI

---

## Qué hace (resumen funcional)

| Funcionalidad | Detalle |
|---|---|
| CRUD de noticias | API REST `/api/noticias` (JSON) y panel web en `/noticias` |
| Autenticación API | JWT (access 15 min + refresh rotativo de un solo uso, revocable) |
| Autorización | Por verbo HTTP: GET público · POST `OPERADOR` · PUT `SUPERVISOR` · DELETE `ADMIN` |
| Panel administrativo | Login por formulario con sesión + CSRF; roles del legado (`nivel` 1/2/3 acumulativos) |
| Aviso por correo | Cada noticia nueva publica un evento `noticia.creada` → consumidor RabbitMQ envía el mail (HTML con plantilla) |
| Fiabilidad del aviso | Reintentos con backoff exponencial; mensajes que no prosperan caen a una **Dead Letter Queue** |
| Documentación API | Swagger UI en `/swagger-ui.html` con botón *Authorize* (bearer) |
| Colección de pruebas | Requests de la API listos para **Bruno** en `bruno/` (login JWT incluido) |
| Anti-XSS | Sanitizado HTML (OWASP) en título/cuerpo al escribir en la base |
| Distribución | Repositorio Git + documentación descargable desde el panel (PDF + Bruno + SQL) |

## Arranque rápido

```powershell
# 1. Base de datos (XAMPP o MySQL 8): crear esquema y datos
#    phpMyAdmin o:  mysql -u root < base-de-datos/ine_demo.sql

# 2. Broker de colas (solo si querés los avisos por correo)
docker compose up -d

# 3. Ejecutar
.\mvnw.cmd spring-boot:run        # (Linux/mac: ./mvnw spring-boot:run)
```

| Acceso | URL | Credenciales (dev) |
|---|---|---|
| Panel | `http://localhost:8080/` | `admin / ClaveAdmin9!` · `supervisor / ClaveSuper9!` · `encuestador / ClaveCampo9!` |
| API | `http://localhost:8080/api/noticias` | Bearer via `POST /api/auth/login` |
| Swagger | `http://localhost:8080/swagger-ui.html` | — |
| Consola RabbitMQ | `http://localhost:15672` | `ine / IneRabbit2026Local` |

## Instancia desplegada (Railway)

El proyecto y su broker corren en la nube; se accede desde cualquier lugar, sin instalación:

| Acceso | URL pública | Credenciales |
|---|---|---|
| Panel + API + Swagger | `https://noticias-ine-spring-boot-production.up.railway.app` | mismas de dev (arriba) |
| Consola RabbitMQ (colas en vivo) | `https://rabbitmq-production-0bde49b7.up.railway.app` | `ine / IneRabbit2026Local` |
| Colección Bruno | se descarga del panel: **"🧪 Descargar Bruno (ZIP)"** | `baseUrl` ya apuntando a la nube |

Crear una noticia (panel o `POST /api/noticias`) publica el evento `noticia.creada` en la cola;
el consumidor lo procesa y la consola RabbitMQ muestra los contadores `publish/deliver/ack` en
vivo. El aviso por correo está desactivado en la nube (`MAIL_ENABLED=false`, sin SMTP), pero el
flujo de mensajería —que es lo que demuestra RabbitMQ— funciona de punta a punta.
Guía completa: [docs/DESPLIEGUE.md](docs/DESPLIEGUE.md) §8.

> Requisitos: JDK 21 · MySQL/MariaDB en 3306 · Docker Desktop (opcional, para las colas).
> Guía completa de ejecución y problemas frecuentes: **[docs/DESPLIEGUE.md](docs/DESPLIEGUE.md)**.

## Documentación técnica

| Documento | Contenido |
|---|---|
| [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md) | Capas, modelo de datos, cadenas de seguridad, topología de colas, flujos de request |
| [docs/DECISIONES.md](docs/DECISIONES.md) | Decisiones de diseño (ADRs): qué se eligió, qué alternativas se descartaron y por qué |
| [docs/DESPLIEGUE.md](docs/DESPLIEGUE.md) | Guía de despliegue local, en LAN y consideraciones de producción |
| [docs/docu_tecnica.md](docs/docu_tecnica.md) / [.pdf](docs/docu_tecnica.pdf) | Documentación técnica formal (entrega): arquitectura, datos, API, seguridad, mensajería, pruebas y variables |
| [PARA-COMPANEROS.md](PARA-COMPANEROS.md) | Guía corta para correr el proyecto en otra PC |
| [manual/MANUAL-DE-DESARROLLO.pdf](manual/MANUAL-DE-DESARROLLO.pdf) | Manual narrativo: cómo se construyó el proyecto, fase por fase, con el código real |

## Estructura

```
├── pom.xml                  dependencias (Spring Boot 4.2, Java 21)
├── Dockerfile               imagen para nube (Railway detecta y despliega)
├── docker-compose.yml       broker RabbitMQ (docker compose up -d)
├── base-de-datos/           dump MySQL con datos de ejemplo
├── bruno/                   colección de requests de la API (con login JWT)
├── manual/                  manual de desarrollo (HTML + PDF + script de generado)
├── docs/                    documentación técnica (esta carpeta)
└── src/main/java/com/example/demo/
    ├── controller/  API REST (Auth, Noticias)
    ├── web/         controladores MVC del panel + endpoints de descarga
    ├── security/    JWT, filter chains, password encoder compatible, roles
    ├── service/     lógica de negocio (noticias, eventos, mail)
    ├── listener/    consumidores de colas (aviso por correo)
    ├── repository/  Spring Data JPA
    ├── model/       entidades (Noticia, Usuario, RefreshToken)
    ├── dto/         moldes JSON (request/response + mensajes de cola)
    ├── config/      Rabbit, Swagger, recursos estáticos, banner de arranque
    ├── exception/   manejo global de errores (ProblemDetail-like)
    └── util/        sanitizador HTML anti-XSS
```

Regla de oro del proyecto: **ningún controller toca la base** (siempre pasa por un service)
y **ninguna plantilla conoce SQL** (solo ve objetos de dominio).

## Configuración por variables de entorno

Todo valor de entorno tiene default de desarrollo; producción se configura **sin tocar código**:

| Variable | Default (dev) | Para qué |
|---|---|---|
| `APPLICATION_BASE_URL` | `http://192.168.31.2:8080` | Base de links en mails y banner |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | localhost:3306/ine · root · vacío | Datasource |
| `JWT_SECRETO` | clave larga de práctica | Firma HS256 (≥32 bytes) — **cambiar siempre en producción** |
| `RABBITMQ_HOST/PORT/USER/PASS` | localhost:5672 · ine | Broker de colas |
| `SMTP_HOST/PORT` | localhost:25 | Servidor de correo (dev: Papercut) |
| `MAIL_ENABLED` | true | Interruptor del aviso por correo |

## Notas

- Repositorio de práctica/estudio con datos ficticios-migrados de un sistema legado;
  las credenciales de `application.properties` son solo de desarrollo local.
- El acceso desde otra PC de la red requiere abrir los puertos del firewall
  (`abrir-puerto-firewall.bat`, ejecutar como administrador).
