# 5. Arquitectura — Diagrama C4 nivel 2 (contenedores)

Todo el sistema conectado, agrupado por el **proveedor de nube** donde vive cada pieza. Cada línea indica el protocolo con que se comunican.

![Diagrama C2 de TCG Store](c4-c2-contenedores.png)

(Versión editable: [`c4-c2-contenedores.svg`](c4-c2-contenedores.svg))

## 5.1 Contenedores

| Contenedor | Tecnología | Dónde | Responsabilidad |
|---|---|---|---|
| Front | React 19, Vite, TypeScript, react-oidc-context | **Vercel** | Interfaz web. Solo habla con el API Gateway (nunca directo con la EC2). |
| Cognito | Amazon Cognito User Pool + App client | **AWS** | Usuarios, grupos Admin / Colaborador / Cliente, emisión de JWT (OAuth 2.0 / OIDC). |
| API Gateway | Amazon API Gateway HTTP API | **AWS** | Entrada única: CORS, autorizador JWT de Cognito, integración HTTP a la EC2 agregando el API Token (`X-Secret-Gateway`). |
| API (BFF) | Spring Boot 4, Java 21, Docker | **AWS EC2** | Reglas de negocio, validación de JWT y roles, JPA a Supabase, publica informes en SNS y compras en Kafka. |
| Apache Kafka | apache/kafka 3.7.0 (KRaft, 1 broker, tópico `compras` con 2 particiones) | **AWS EC2** (Docker Compose) | Bus de eventos de compra. Puerto 9092 solo dentro de la red Docker `tcgstore-net`. |
| Kafka UI | provectuslabs/kafka-ui | **AWS EC2** | Consola web del broker (tópicos, mensajes, grupos). Solo en `127.0.0.1:8080`, se abre con túnel SSH. |
| Consumer pago 1 · cobro | Node.js 22, kafkajs, pg | **AWS EC2** | Grupo `pagos-cobro`: autoriza (simulado) el cobro y actualiza `orders.payment_status`. |
| Consumer pago 2 · inventario | Node.js 22, kafkajs, pg | **AWS EC2** | Grupo `pagos-inventario`: descuenta stock en `cards` y actualiza `orders.stock_status`. |
| Consumer logs | Node.js 22, kafkajs, AWS SDK v3 | **AWS EC2** | Grupo `logs`: invoca la Lambda `purchase-logger` con cada evento. |
| SNS + 4 SQS (+DLQ) | Amazon SNS, Amazon SQS | **AWS** | Fan-out de solicitudes de informe con filtro por `type`; reintentos y cola de mensajes fallidos. |
| Lambdas de informes | AWS Lambda, Node.js 22 | **AWS** | `recorder`, `generator`, `stock-alert`, `mailer` (Evaluación 2). |
| Lambda de logs | AWS Lambda, Node.js 22 | **AWS** | `purchase-logger`: guarda cada evento de compra en DynamoDB. |
| DynamoDB | Amazon DynamoDB (tabla `tcgstore-event-logs`, clave `eventId`, TTL 30 días) | **AWS** | Base NoSQL de logs de eventos. |
| PostgreSQL | Supabase (session pooler, TLS) | **Supabase** | Base SQL: `cards`, `report_requests`, `orders`, `order_items`. |
| API del profesor | HTTPS REST + ApiKey | **Externo** | Servicio de avisos y de correo (Resend). |

## 5.2 Por qué dos sistemas de mensajería

| | SNS + SQS + Lambda (informes) | Kafka + consumers (compras) |
|---|---|---|
| Tipo de trabajo | Tareas puntuales que se ejecutan una vez | Flujo de eventos que varios procesos leen por su cuenta |
| Reparto | SNS copia el mensaje a cada cola según su filtro | Cada **grupo** de consumers recibe su propia copia; dentro de un grupo las particiones se reparten |
| Reintentos | SQS: 3 intentos y DLQ | Kafka no confirma el offset si el consumer falla, y lo vuelve a entregar |
| Historial | El mensaje se borra al procesarse | El tópico conserva los mensajes (se pueden ver en Kafka UI) |
| Cómputo | Serverless (Lambda) | Procesos Node.js siempre encendidos en la EC2 |

## 5.3 Decisiones de diseño

1. **Kafka en la misma EC2 que la API.** Lo acordado con el profesor. La instancia se subió de t3.small (2 GB) a **t3.medium (4 GB)** y cada contenedor tiene un límite de memoria. La API y Kafka comparten la red Docker `tcgstore-net`, por lo que el broker no se publica a internet.
2. **Persistencia políglota.** Las compras (datos transaccionales, relaciones con `cards`) van a **PostgreSQL**; los logs de eventos (escritura masiva, sin relaciones, consulta por clave) van a **DynamoDB**. Supabase no se reemplaza.
3. **La compra responde 202.** El BFF guarda la compra y publica el evento; no espera el cobro ni el stock. El usuario ve el resultado en "Mis compras".
4. **El BFF confirma la fila antes de publicar.** `CompraService.crear()` no es transaccional a propósito: el `save()` hace COMMIT antes de enviar a Kafka, así el consumer siempre encuentra la compra.
5. **Pago en dos partes con compensación.** Cobro e inventario son independientes. Cada uno bloquea la fila de la compra (`SELECT … FOR UPDATE`) y, si su parte falla después de que la otra terminó, compensa (devuelve stock o reembolsa). Es un patrón *saga* coreografiado.
6. **Key de Kafka = id de la compra.** Todos los eventos de una compra van a la misma partición y se procesan en orden.
7. **Idempotencia en cada consumidor.** Kafka y SQS entregan "al menos una vez"; repetir un mensaje nunca duplica un cobro, un descuento ni un log.
8. **Sin credenciales de AWS en la EC2 ni en el código.** La API y el consumer de logs usan el rol de la instancia (`LabInstanceProfile`); las Lambdas usan `LabRole`.

## 5.4 Seguridad (defensa en profundidad)

1. Cognito autentica y entrega el JWT con los grupos.
2. API Gateway rechaza sin token (401) y solo admite el origen de Vercel (CORS).
3. El Gateway agrega el API Token; la EC2 responde 403 a cualquier petición directa sin él.
4. El BFF vuelve a validar el JWT (firma, issuer, audiencia) y el rol de cada endpoint.
5. Kafka, Kafka UI y los consumers no tienen puertos abiertos a internet.
6. Los secretos viven en GitHub Secrets, en las variables de entorno de Lambda y en un `.env` creado por el deploy (permisos 600), nunca en git.
7. RLS activado en las tablas de Supabase.

## 5.5 Repositorios

| Repositorio | Contenido | CI/CD | C3 |
|---|---|---|---|
| TCGstore-FRONT | React (Vercel) | Vercel (push a main) | README del repo |
| TCGstore-BFF (este) | API Spring Boot + documentación del sistema + C2 | `deploy.yml`: GHCR + SSH a EC2 | [README](../README.md#c3--componentes-de-la-api) |
| TCGstore-Kafka | docker-compose (Kafka, Kafka UI) + 3 consumers Node.js | `deploy.yml`: GHCR + SCP/SSH + docker compose | README del repo |
| TCGstore-Lambdas | 5 Lambdas Node.js + scripts PowerShell | `deploy-lambdas.yml`: zip + AWS CLI | README del repo |
