# ============================================================
#  Imagen del panel de noticias (Spring Boot 4.2 / Java 21)
#  Pensada para Railway: detecta este Dockerfile y construye
#  multi-etapa (build con Maven + runtime solo JRE).
#  Railway inyecta PORT y las variables MYSQL* del servicio
#  de base de datos; la app las lee desde application.properties.
# ============================================================

# ---- Etapa 1: build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Primero solo el POM: la capa de dependencias queda cacheada
# y no se re-descarga salvo que cambie el pom.xml
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q -DskipTests package

# ---- Etapa 2: runtime (solo JRE, imagen final chica) ----
FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /workspace/target/demo-0.0.1-SNAPSHOT.jar app.jar

# Documentacion que sirven /manual y /manual/descargar (leen del directorio de
# trabajo /app, igual que en desarrollo): manual HTML+PDF, guias, docs y SQL JWT
COPY manual/MANUAL-DE-DESARROLLO.html manual/MANUAL-DE-DESARROLLO.pdf manual/
COPY README.md PARA-COMPANEROS.md ./
COPY docs/ docs/
COPY bruno/README.md bruno/
COPY src/main/resources/sql/jwt_schema.sql src/main/resources/sql/

# Mismo criterio horario que en desarrollo local
ENV JAVA_TOOL_OPTIONS="-Duser.timezone=America/Asuncion"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
