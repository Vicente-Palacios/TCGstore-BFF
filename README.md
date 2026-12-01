```
⠸⣷⣦⠤⡀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⢀⣀⣠⣤⠀⠀⠀
⠀⠙⣿⡄⠈⠑⢄⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⣀⠔⠊⠉⣿⡿⠁⠀⠀⠀
⠀⠀⠈⠣⡀⠀⠀⠑⢄⠀⠀⠀⠀⠀⠀⠀⠀⠀⡠⠊⠁⠀⠀⣰⠟⠀⠀⠀⣀⣀
⠀⠀⠀⠀⠈⠢⣄⠀⡈⠒⠊⠉⠁⠀⠈⠉⠑⠚⠀⠀⣀⠔⢊⣠⠤⠒⠊⠉⠀⡜
⠀⠀⠀⠀⠀⠀⠀⡽⠁⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠩⡔⠊⠁⠀⠀⠀⠀⠀⠀⠇
⠀⠀⠀⠀⠀⠀⠀⡇⢠⡤⢄⠀⠀⠀⠀⠀⡠⢤⣄⠀⡇⠀⠀⠀⠀⠀⠀⠀⢰⠀
⠀⠀⠀⠀⠀⠀⢀⠇⠹⠿⠟⠀⠀⠤⠀⠀⠻⠿⠟⠀⣇⠀⠀⡀⠠⠄⠒⠊⠁⠀
⠀⠀⠀⠀⠀⠀⢸⣿⣿⡆⠀⠰⠤⠖⠦⠴⠀⢀⣶⣿⣿⠀⠙⢄⠀⠀⠀⠀⠀⠀
⠀⠀⠀⠀⠀⠀⠀⢻⣿⠃⠀⠀⠀⠀⠀⠀⠀⠈⠿⡿⠛⢄⠀⠀⠱⣄⠀⠀⠀⠀
⠀⠀⠀⠀⠀⠀⠀⢸⠈⠓⠦⠀⣀⣀⣀⠀⡠⠴⠊⠹⡞⣁⠤⠒⠉⠀⠀⠀⠀⠀
⠀⠀⠀⠀⠀⠀⣠⠃⠀⠀⠀⠀⡌⠉⠉⡤⠀⠀⠀⠀⢻⠿⠆⠀⠀⠀⠀⠀⠀⠀
⠀⠀⠀⠀⠀⠰⠁⡀⠀⠀⠀⠀⢸⠀⢰⠃⠀⠀⠀⢠⠀⢣⠀⠀⠀⠀⠀⠀⠀⠀
⠀⠀⠀⢶⣗⠧⡀⢳⠀⠀⠀⠀⢸⣀⣸⠀⠀⠀⢀⡜⠀⣸⢤⣶⠀⠀⠀⠀⠀⠀
⠀⠀⠀⠈⠻⣿⣦⣈⣧⡀⠀⠀⢸⣿⣿⠀⠀⢀⣼⡀⣨⣿⡿⠁⠀⠀⠀⠀⠀⠀
⠀⠀⠀⠀⠀⠈⠻⠿⠿⠓⠄⠤⠘⠉⠙⠤⢀⠾⠿⣿⠟⠋
```

# TCG Store — API (Backend for Frontend)

API REST de TCG Store en **Spring Boot 4 / Java 21**, desplegada con Docker en **Amazon EC2** mediante GitHub Actions. Administra el catálogo de cartas en PostgreSQL (Supabase), valida los JWT de Amazon Cognito, publica solicitudes de informe en **Amazon SNS** y publica las compras en **Apache Kafka**.

Este repositorio también contiene la **documentación de todo el sistema** y el diagrama **C4 nivel 2**.

## Documentación del sistema

| Documento | Contenido |
|---|---|
| [1. Contexto y alcance](docs/01-contexto-y-alcance.md) | Contexto, levantamiento del problema, objetivos, roles y su alcance, restricciones |
| [2. Requerimientos](docs/02-requerimientos.md) | RF y RNF |
| [3. Historias de usuario](docs/03-historias-de-usuario.md) | HU con criterios de aceptación |
| [4. Flujos](docs/04-flujos.md) | Inicio de sesión, petición autenticada, informe, compra con Kafka, estados de la compra, CI/CD |
| [5. Arquitectura C2](docs/05-arquitectura-c2.md) | Diagrama C4 de contenedores, decisiones de diseño, seguridad |

![Diagrama C2](docs/c4-c2-contenedores.png)

## C3 — Componentes de la API

```mermaid
flowchart TD
    GW[API Gateway<br/>JWT + X-Secret-Gateway] --> SEC

    subgraph SEC[Seguridad · config/ y security/]
        F1[SecretGatewayFilter<br/>403 si falta el API Token]
        F2[OAuth2 Resource Server<br/>JwtDecoderConfig + AudienceValidator]
        F3[CognitoJwtAuthenticationConverter<br/>cognito:groups → ROLE_*]
        F1 --> F2 --> F3
    end

    SEC --> CC & IC & PC & HC

    subgraph CARDS[cards/]
        CC[CardController] --> CS[CardService] --> CR[CardRepository]
    end
    subgraph INF[module/informes/]
        IC[InformeController] --> IS[InformeService] --> ICL[InformeClient]
    end
    subgraph COM[module/compras/]
        PC[CompraController] --> PS[CompraService]
        PS --> PR[CompraRepository]
        PS --> PCL[CompraClient]
    end
    HC[HealthCheckController]

    PS -. lee precios y stock .-> CR
    CR --> DB[(Supabase PostgreSQL<br/>cards)]
    PR --> DB2[(Supabase PostgreSQL<br/>orders · order_items)]
    ICL -->|AWS SDK · sns:Publish| SNS[[Amazon SNS<br/>report-events]]
    PCL -->|KafkaTemplate · kafka:9092| KAF[[Kafka<br/>tópico compras]]
```

| Capa | Clases | Responsabilidad |
|---|---|---|
| **Controller** | `CardController`, `InformeController`, `CompraController`, `HealthCheckController` | Contrato HTTP, validación del cuerpo (`@Valid`), autorización por rol (`@PreAuthorize`), códigos de respuesta. |
| **Service** | `CardService`, `InformeService`, `CompraService` | Reglas de negocio: identidad desde el JWT, precios desde la BD, validación de stock, armado de eventos. |
| **Repository** | `CardRepository`, `CompraRepository` | Acceso a PostgreSQL con Spring Data JPA. |
| **Client** | `InformeClient` (SNS), `CompraClient` (Kafka) | Única clase de cada módulo que habla con la mensajería; traduce errores a 502/503. |
| **DTO** | `CardRequestDto`, `CompraRequestDto`, `CompraResponseDto`, `InformeMessage`, `CompraEvent` | Contratos de entrada/salida y forma de los mensajes; separan el JSON del modelo persistido. |
| **Entity** | `Card`, `Compra` (`orders`), `CompraItem` (`order_items`) | Modelo JPA. |
| **Config / Security** | `SecurityConfig`, `SecretGatewayFilter`, `SnsConfig`, `JwtDecoderConfig`, `AudienceValidator`, `CognitoJwtAuthenticationConverter` | Filtros, validación del token y roles, clientes de AWS. |

## Endpoints

| Método | Ruta | Rol | Respuesta |
|---|---|---|---|
| GET | `/api/cards`, `/api/cards/{id}` | Autenticado | 200 / 404 |
| POST | `/api/cards` | Admin, Colaborador | 201 |
| PUT / PATCH | `/api/cards/{id}` | Admin, Colaborador | 200 / 404 |
| DELETE | `/api/cards/{id}` | Admin | 204 / 404 |
| POST | `/api/informes/generar` | Admin | 202 `{informeId, status}` |
| POST | `/api/compras` | Cliente | 202 `{compraId, status, total}` · 409 sin stock · 503 Kafka no disponible |
| GET | `/api/compras/mias` | Cliente | 200 lista de compras del usuario del token |
| GET | `/api/health` | Autenticado | 200 UP / 503 DOWN (base de datos) |

Sin JWT: **401** (API Gateway). Sin API Token o sin el rol: **403**.

### POST /api/compras

```json
{ "items": [ { "cardId": "id-de-la-carta", "quantity": 2 } ] }
```

El cuerpo solo dice **qué** cartas y **cuántas**. El precio sale de la base de datos y el comprador del JWT (`email` y `sub`). Máximo 20 líneas y 99 unidades por carta.

### Evento publicado en Kafka (tópico `compras`, key = id de la compra)

```json
{
  "type": "compra.creada",
  "eventId": "uuid",
  "occurredAt": "2026-11-25T13:00:00Z",
  "body": {
    "orderId": "uuid",
    "buyer": "cliente@correo.cl",
    "buyerId": "sub-de-cognito",
    "items": [ { "cardId": "…", "name": "Charizard", "quantity": 2, "unitPrice": 120.0 } ],
    "total": 240.0,
    "createdAt": "2026-11-25T13:00:00Z"
  }
}
```

Lo consumen 3 grupos (repositorio **TCGstore-Kafka**): `pagos-cobro`, `pagos-inventario` y `logs`.

### Evento publicado en SNS (informes, Evaluación 2)

```json
{ "type": "report.requested", "body": { "requestId": "uuid", "requester": "admin@correo.cl", "requesterId": "sub", "reportType": "top-products", "params": {}, "requestedAt": "…" } }
```

## Base de datos

Ejecutar una vez en Supabase (SQL Editor) el script [`sql/orders.sql`](sql/orders.sql): crea `orders` y `order_items` y activa RLS. Las tablas `cards` y `report_requests` ya existen (Evaluaciones 1 y 2).

## Variables de entorno

| Variable | Uso |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión JDBC a Supabase (session pooler) |
| `COGNITO_ISSUER_URI`, `COGNITO_CLIENT_ID` | Validación del JWT |
| `API_GATEWAY_SECRET` | Valor esperado en `X-Secret-Gateway` |
| `SNS_TOPIC_ARN`, `AWS_REGION` | Publicación de informes (credenciales: rol de la EC2) |
| `KAFKA_BOOTSTRAP_SERVERS` | `kafka:9092` en la EC2 (red Docker `tcgstore-net`); `localhost:9092` por defecto |
| `KAFKA_TOPIC_COMPRAS` | `compras` por defecto |
| `PORT` | 8080 por defecto |

Nunca guardes contraseñas ni tokens en el repositorio.

## Despliegue (CI/CD)

Cada push a `main` ejecuta [`.github/workflows/deploy.yml`](.github/workflows/deploy.yml):

1. `./gradlew bootJar` con JDK 21.
2. Construye la imagen Docker y la sube a GHCR.
3. Por SSH en la EC2: crea la red `tcgstore-net` si no existe, descarga la imagen y levanta el contenedor `tcgstore` (puerto 80 → 8080) en esa red, para que la API alcance a Kafka como `kafka:9092`.

| Tipo | Nombre |
|---|---|
| Variables | `TARGET_HOST_IP`, `COGNITO_ISSUER_URI`, `COGNITO_CLIENT_ID`, `SNS_TOPIC_ARN` |
| Secrets | `EC2_SSH_KEY`, `API_GATEWAY_SECRET`, `SUPABASE_DB_USER`, `SUPABASE_DB_PASSWORD`, `GH_CR_PAT` |

Kafka y los consumers se despliegan desde el repositorio **TCGstore-Kafka**, en la misma EC2.

## Ejecución local

```powershell
$env:DB_URL = "jdbc:postgresql://<host>:5432/postgres"
$env:DB_USER = "<usuario>"; $env:DB_PASSWORD = "<contraseña>"
$env:COGNITO_ISSUER_URI = "https://cognito-idp.us-east-1.amazonaws.com/<pool-id>"
$env:COGNITO_CLIENT_ID = "<client-id>"
$env:API_GATEWAY_SECRET = "<secreto>"
$env:KAFKA_BOOTSTRAP_SERVERS = "localhost:9092"
.\gradlew.bat bootRun
```

## Problemas frecuentes

| Síntoma | Revisar |
|---|---|
| 403 antes de validar el JWT | Cabecera `X-Secret-Gateway` del API Gateway |
| 401 con token | Expiración, issuer y client ID del JWT |
| 403 con token válido | Grupo de Cognito del usuario |
| 503 al comprar | Kafka caído o el contenedor `tcgstore` fuera de la red `tcgstore-net` (`docker network inspect tcgstore-net`) |
| La compra queda en "Procesando" | Consumers detenidos: `docker logs consumer-pago-cobro` / `consumer-pago-inventario` en la EC2 |
| Error al pedir informe | ARN del topic SNS y rol de la EC2 |
