# Módulo 2 – API de Gestión de Pólizas (+ Front Angular)

API REST en Spring Boot para gestión de pólizas de arrendamiento (individuales y colectivas) y sus riesgos, según el caso técnico simplificado. Como valor agregado sobre lo pedido: **frontend en Angular**, **login con JWT (Bearer)** y **autorización por roles**.

## Stack

- **Backend**: Java 17, Spring Boot 3.5 (Web, Data JPA, Validation, Security + OAuth2 Resource Server, Actuator)
- **Front**: Angular 19 (componentes standalone, signals, reactive forms, route guards), servido por el propio Spring Boot
- H2 en memoria (para ejecutar sin instalar nada; cambiar a PostgreSQL/Oracle es solo configuración del datasource)
- springdoc-openapi (Swagger UI)
- JUnit 5 + Mockito + MockMvc (**45 pruebas**)

## Cómo ejecutar

### Opción 1: un solo comando con Docker (recomendada, no requiere Java ni Node)

```bash
./start.sh        # macOS / Linux
start.bat         # Windows (también funciona con doble clic)
```

El script verifica que Docker esté instalado y corriendo, construye la imagen, levanta el contenedor, espera el health check y abre el navegador con la aplicación lista. Si el puerto 8080 está ocupado: `POLIZAS_PORT=8081 ./start.sh`.

Equivalente manual: `docker compose up --build`. Para detener: `docker compose down`.

El [Dockerfile](Dockerfile) es multi-etapa: compila el front Angular (Node), empaqueta el backend con el front embebido (Maven) y produce una imagen final liviana solo con el JRE y usuario no root.

### Opción 2: Maven local

Requisitos: Java 17+ (Maven no es necesario si se usa el wrapper incluido; Node tampoco, el front ya viene compilado en `src/main/resources/static`).

```bash
./mvnw spring-boot:run     # (o mvn spring-boot:run)
```

- **Aplicación completa (front + API)**: http://localhost:8080
- **Swagger UI**: http://localhost:8080/swagger-ui.html (botón *Authorize*: API key y Bearer)
- **Consola H2**: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:polizasdb`, usuario `sa`, sin contraseña)
- **Health check**: http://localhost:8080/actuator/health
- Colección de peticiones lista para usar: [requests.http](requests.http)

Pruebas:

```bash
./mvnw test
```

### Usuarios demo

| Usuario | Contraseña | Rol | Permisos |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | Consultar, renovar, cancelar, agregar riesgos |
| `consulta` | `consulta123` | CONSULTA | Solo lectura (el front oculta las acciones y el backend responde 403) |

## Seguridad (dos capas)

1. **`x-api-key: 123456`** — identifica a la **aplicación cliente**. Lo valida un filtro simple ([ApiKeyFilter](src/main/java/com/prueba/polizas/config/ApiKeyFilter.java)) sobre `/polizas/**` y `/riesgos/**`; configurable vía `app.api-key`.
2. **JWT Bearer** (plus) — identifica al **usuario**. `POST /auth/login` valida credenciales (BCrypt en BD) y emite un token firmado HS256 con expiración de 1 hora ([AuthService](src/main/java/com/prueba/polizas/service/AuthService.java)). Spring Security lo valida como resource server y aplica autorización por rol ([SecurityConfig](src/main/java/com/prueba/polizas/config/SecurityConfig.java)): lectura para ADMIN y CONSULTA, escritura solo ADMIN.

Decisiones de seguridad documentadas: API stateless sin cookies (por eso CSRF deshabilitado), mensaje de login genérico (no revela si el usuario existe), secreto JWT en yml **solo para la prueba** (en producción: variable de entorno o gestor de secretos), y el front guarda el token en localStorage por simplicidad (la alternativa con cookie httpOnly queda anotada como mejora frente a XSS).

## Endpoints

| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| POST | `/auth/login` | público | Devuelve el JWT y los datos del usuario |
| GET | `/auth/me` | autenticado | Usuario del token vigente |
| GET | `/polizas?tipo=&estado=` | ADMIN, CONSULTA | Lista pólizas, filtros opcionales |
| POST | `/polizas` | ADMIN | Crea una póliza (plus). La prima se calcula sola (canon × meses) y las individuales nacen con su único riesgo → 201 |
| GET | `/polizas/{id}/riesgos` | ADMIN, CONSULTA | Riesgos de una póliza |
| POST | `/polizas/{id}/renovar` | ADMIN | +IPC a canon y prima, extiende vigencia, estado `RENOVADA`. Cuerpo opcional `{"ipcPorcentaje": 5.2}` |
| POST | `/polizas/{id}/cancelar` | ADMIN | Cancela la póliza y todos sus riesgos |
| POST | `/polizas/{id}/riesgos` | ADMIN | Agrega un riesgo (solo colectivas) → 201 |
| POST | `/riesgos/{id}/cancelar` | ADMIN | Cancela un riesgo puntual |
| POST | `/core-mock/evento` | público* | Mock del CORE: registra en logs el intento de envío |

\* Simula un sistema externo con seguridad propia, por eso queda fuera del filtro.

Ejemplo rápido:

```bash
TOKEN=$(curl -s -X POST -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' \
  http://localhost:8080/auth/login | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")

curl -H "x-api-key: 123456" -H "Authorization: Bearer $TOKEN" \
  "http://localhost:8080/polizas?tipo=COLECTIVA&estado=ACTIVA"
```

Códigos de error: `400` validación, `401` sin credenciales / token o API key inválidos, `403` rol sin permisos, `404` recurso inexistente, `409` regla de negocio violada. Todos con el mismo formato `ErrorResponse` (timestamp, status, mensaje, path).

## Front Angular

Fuente en [frontend/](frontend/); la versión compilada ya está en `src/main/resources/static`, así que **el evaluador no necesita Node**: Spring Boot sirve la SPA en `http://localhost:8080`.

- **Tema inspirado en Seguros Bolívar**: paleta tomada de segurosbolivar.com (verde institucional `#016d38`/`#005833`, amarillo `#ffe16f` en los CTA tipo píldora, fondos verde tenue). Definida con variables CSS en [styles.css](frontend/src/styles.css) para cambiarla en un solo lugar.
- **Login** contra `/auth/login`, restauración de sesión y logout.
- **Panel de pólizas**: filtros por tipo/estado, tabla con badges de estado y moneda es-CO, **creación de pólizas** (modal con prima calculada en vivo y dirección del riesgo obligatoria para individuales), panel de riesgos por póliza, renovar (con IPC opcional), cancelar póliza/riesgo y agregar riesgos a colectivas.
- **Manejo por rol**: el usuario CONSULTA no ve las acciones de escritura (y si las intentara, el backend responde 403 — defensa en profundidad).
- Técnica: componentes standalone, signals, reactive forms, route guard ([auth.guard.ts](frontend/src/app/core/auth.guard.ts)) e interceptor HTTP ([auth.interceptor.ts](frontend/src/app/core/auth.interceptor.ts)) que agrega `x-api-key` + `Authorization` y cierra sesión ante un 401.

Para desarrollarlo (requiere Node 20+):

```bash
cd frontend
npm install
npm start          # ng serve con proxy hacia localhost:8080
```

Para regenerar la versión embebida: `npm run build` y copiar `dist/polizas-front/browser/*` a `../src/main/resources/static/`.

## Estructura

```
├── .github/workflows/ci.yml         # pipeline de CI (GitHub Actions)
├── start.sh / start.bat             # arranque en un comando (Docker)
├── docker-compose.yml               # orquestación del contenedor
├── Dockerfile                       # build multi-etapa (front + back + JRE)
├── requests.http                    # colección de peticiones de ejemplo
├── frontend/                        # SPA Angular 19 (fuente)
└── src/main/java/com/prueba/polizas
    ├── controller/   PolizaController, RiesgoController, AuthController, CoreMockController, SpaController
    ├── service/      PolizaService, RiesgoService, AuthService, CoreClient
    ├── repository/   PolizaRepository, RiesgoRepository, UsuarioRepository
    ├── model/        Poliza, Riesgo, Usuario + enums
    ├── dto/          requests/responses (records) + ErrorResponse
    ├── exception/    BusinessException, NotFoundException, InvalidCredentialsException, GlobalExceptionHandler
    └── config/       SecurityConfig (JWT + roles), ApiKeyFilter, OpenApiConfig
```

## Reglas de negocio y dónde están implementadas

| Regla | Implementación |
|---|---|
| Una póliza individual solo puede tener 1 riesgo | `PolizaService.crear` exige la dirección del inmueble y crea el riesgo único (arrendatario = tomador); `RiesgoService.agregar` solo admite colectivas |
| Prima = canon mensual × meses de vigencia | `PolizaService.crear` la calcula; no se recibe del cliente |
| No se puede renovar una póliza cancelada | `PolizaService.renovar` → 409 |
| Cancelar una póliza cancela todos sus riesgos | `PolizaService.cancelar` |
| Agregar riesgo exige validar el tipo de póliza | `RiesgoService.agregar` → 409 si no es colectiva |
| Toda acción que modifica estados notifica al CORE | `CoreClient` invocado en renovar, cancelar póliza, agregar riesgo y cancelar riesgo |

## Decisiones y supuestos

1. **Creación de pólizas**: el enunciado ("solo lo esencial") no la pedía; se agregó como plus para redondear el front. El número de póliza se genera automáticamente (`POL-<id>`), la prima nunca la digita el cliente y `data.sql` sigue precargando los casos demo.
2. **IPC**: opcional en el cuerpo de la renovación; si no llega, aplica `app.ipc-por-defecto`. En un sistema real vendría de una tabla de parámetros.
3. **La renovación extiende la vigencia** por el mismo periodo inicial (regla de negocio del enunciado general de la prueba).
4. **Notificación al CORE best-effort**: si el mock no responde, la operación local no se revierte y queda el warning en logs. En producción sería un outbox con reintentos.
5. **No se permite agregar riesgos a una póliza cancelada** (supuesto razonable, no especificado).
6. **Cancelar un riesgo no cambia el estado de la póliza** (no especificado).
7. Una póliza `RENOVADA` puede volver a renovarse (la regla solo prohíbe renovar canceladas).
8. **JWT + roles no estaban pedidos**: son valor agregado; el requisito original (`x-api-key`) se mantiene intacto.

## Pruebas (45)

- **Unitarias (Mockito)**: matemática de la renovación (IPC explícito y por defecto), reglas de negocio de pólizas y riesgos, y que las operaciones rechazadas no llamen al CORE ni persistan.
- **Integración (MockMvc, app completa con seguridad)**: login y emisión de token, 401 sin/con credenciales inválidas, 403 del rol CONSULTA en escritura, API key + Bearer en conjunto, todos los endpoints de negocio y la cascada de cancelación. La URL del CORE apunta a un puerto muerto para probar que la app resiste un CORE caído.

## Integración continua

El repositorio incluye un pipeline de GitHub Actions ([.github/workflows/ci.yml](.github/workflows/ci.yml)) que corre automáticamente en cada push y pull request: compila el backend y ejecuta las 45 pruebas (JDK 17), y construye el front Angular (Node 20). No requiere configuración adicional: GitHub lo detecta al subir el repo y los resultados quedan en la pestaña **Actions**.

## Mejoras que haría con más tiempo

- Paginación en el listado y `join fetch` para evitar N+1.
- Refresh tokens y revocación (lista de bloqueo) para el JWT.
- Outbox + idempotencia para la integración con el CORE.
- Bloqueo optimista (`@Version`) para concurrencia en renovación/cancelación.
- Análisis estático (SonarQube) y publicación de la imagen Docker en el pipeline de CI.
- PostgreSQL como servicio en el compose (hoy H2 en memoria a propósito, para una demo sin estado que se reinicia limpia).
