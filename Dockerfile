# Build multi-etapa: compila el front Angular y el backend dentro de Docker,
# así el evaluador no necesita Java, Maven ni Node instalados.

# ---- Etapa 1: build del front Angular ----
FROM node:20-alpine AS front
WORKDIR /front
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-fund --no-audit
COPY frontend/ ./
RUN npm run build

# ---- Etapa 2: build del backend (el front queda embebido en el jar) ----
FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /build
# Primero solo el pom para cachear la descarga de dependencias entre builds
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src ./src
COPY --from=front /front/dist/polizas-front/browser/ src/main/resources/static/
# Los tests corren en local/CI con ./mvnw test; el build de la imagen solo empaqueta
RUN mvn -B -q package -DskipTests

# ---- Etapa 3: imagen final liviana (solo JRE), usuario no root ----
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 appuser
USER appuser
COPY --from=backend /build/target/polizas-api-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
