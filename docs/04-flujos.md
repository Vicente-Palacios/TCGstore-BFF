# 4. Flujos de la aplicación

Los diagramas usan Mermaid (GitHub los dibuja directamente).

## 4.1 Inicio de sesión (OAuth 2.0 Authorization Code con Cognito)

```mermaid
sequenceDiagram
    actor U as Usuario
    participant F as Front (React · Vercel)
    participant C as Amazon Cognito
    U->>F: Abre la app y pulsa "Entrar con Cognito"
    F->>C: Redirige al Hosted UI (client_id, redirect_uri, scope openid email)
    U->>C: Escribe email y contraseña
    C-->>F: Vuelve a la app con un "code"
    F->>C: Canjea el code por tokens (react-oidc-context)
    C-->>F: id_token + access_token (JWT con cognito:groups)
    F->>F: Lee el rol del token y arma el menú (Admin / Colaborador / Cliente)
```

## 4.2 Petición autenticada (por ejemplo, listar cartas)

```mermaid
sequenceDiagram
    participant F as Front
    participant G as API Gateway
    participant B as API Spring Boot (EC2)
    participant D as Supabase PostgreSQL
    F->>G: GET /api/cards · Authorization: Bearer JWT
    G->>G: Autorizador JWT: firma, issuer, expiración (si falla: 401)
    G->>B: Reenvía + cabecera X-Secret-Gateway (API Token)
    B->>B: SecretGatewayFilter (si no coincide: 403) · valida JWT · @PreAuthorize por rol
    B->>D: SELECT cards (JPA · JDBC · TLS)
    D-->>B: filas
    B-->>G: 200 JSON
    G-->>F: 200 JSON + cabeceras CORS
```

## 4.3 Informe asíncrono (Evaluación 2)

```mermaid
sequenceDiagram
    actor A as Admin
    participant B as API Spring Boot
    participant S as SNS report-events
    participant Q as 4 colas SQS (+DLQ)
    participant L as 4 Lambdas
    participant D as Supabase
    participant P as API del profesor
    A->>B: POST /api/informes/generar (vía API Gateway)
    B->>S: Publish {type: report.requested, requestId, email del JWT}
    B-->>A: 202 Accepted {informeId}
    S->>Q: Fan-out con filtro por "type"
    Q->>L: Event source mapping (lotes, reintentos x3, DLQ)
    L->>D: recorder guarda la solicitud · generator / stock-alert / mailer leen cards
    L->>P: 2 avisos (top 10 y stock bajo) + 1 correo (cartas Secretas)
```

## 4.4 Compra con Kafka (Evaluación 3)

```mermaid
sequenceDiagram
    actor C as Cliente
    participant F as Front
    participant B as API Spring Boot
    participant D as Supabase
    participant K as Kafka (tópico compras)
    participant P1 as Consumer pago-cobro
    participant P2 as Consumer pago-inventario
    participant CL as Consumer logs
    participant LL as Lambda purchase-logger
    participant DY as DynamoDB
    C->>F: "Confirmar compra"
    F->>B: POST /api/compras {items: [cardId, quantity]} (vía API Gateway)
    B->>D: Lee precios y stock · INSERT orders + order_items (PENDIENTE)
    B->>K: Produce compra.creada (key = id de la compra)
    B-->>F: 202 Accepted {compraId}
    F->>F: Vacía el carrito y abre "Mis compras"
    par Cada grupo recibe su propia copia
        K->>P1: compra.creada (grupo pagos-cobro)
        P1->>D: Autoriza el cobro → payment_status APROBADO / RECHAZADO
        P1->>K: compra.pago-procesado
    and
        K->>P2: compra.creada (grupo pagos-inventario)
        P2->>D: Descuenta stock (todo o nada) → stock_status DESCONTADO / SIN_STOCK
        P2->>K: compra.stock-procesado
    and
        K->>CL: todos los eventos (grupo logs)
        CL->>LL: Invoke (AWS SDK)
        LL->>DY: PutItem (sin duplicados)
    end
    loop cada 3 s mientras esté PENDIENTE
        F->>B: GET /api/compras/mias
        B-->>F: estado, pago e inventario
    end
```

### Estados de una compra

Los dos consumers trabajan en paralelo y en cualquier orden. Cada uno bloquea la fila de la compra (`SELECT … FOR UPDATE`) mientras actualiza su parte, así nunca se pisan.

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE: BFF registra la compra
    PENDIENTE --> COMPLETADA: pago APROBADO y stock DESCONTADO
    PENDIENTE --> RECHAZADA: pago RECHAZADO o stock SIN_STOCK
    PENDIENTE --> ERROR: Kafka no recibió el evento (503)
    COMPLETADA --> [*]
    RECHAZADA --> [*]
    ERROR --> [*]
```

| Caso | Pago (cobro) | Inventario | Estado |
|---|---|---|---|
| Todo bien | APROBADO | DESCONTADO | COMPLETADA |
| Falta stock, el cobro ya estaba aprobado | REEMBOLSADO | SIN_STOCK | RECHAZADA |
| Falta stock, el cobro aún no llega | ANULADO (no se cobra) | SIN_STOCK | RECHAZADA |
| Cobro rechazado, el stock ya estaba descontado | RECHAZADO | DEVUELTO | RECHAZADA |
| Cobro rechazado antes que el inventario | RECHAZADO | NO_APLICA | RECHAZADA |

## 4.5 Despliegue (CI/CD)

```mermaid
flowchart LR
    dev[git push a main] --> A1[Actions: TCGstore-BFF]
    dev --> A2[Actions: TCGstore-Kafka]
    dev --> A3[Actions: TCGstore-Lambdas]
    A1 -->|gradle bootJar · docker build| GH[(GHCR)]
    A2 -->|docker build consumers| GH
    A1 -->|SSH: docker run en red tcgstore-net| EC2[EC2]
    A2 -->|SCP compose + SSH: docker compose up| EC2
    GH -->|docker pull| EC2
    A3 -->|zip + aws lambda update-function-code| LAM[AWS Lambda]
    A3 -->|create-table si falta| DDB[(DynamoDB)]
```
