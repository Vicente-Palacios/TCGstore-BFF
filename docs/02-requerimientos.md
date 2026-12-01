# 2. Requerimientos

## 2.1 Requerimientos funcionales (RF)

| ID | Requerimiento | Rol | Evaluación |
|---|---|---|---|
| RF-01 | El usuario inicia sesión con Amazon Cognito (Hosted UI, OAuth 2.0 Authorization Code) y cierra sesión. | Todos | 1 |
| RF-02 | El sistema muestra el menú y las pantallas según el grupo de Cognito del usuario. | Todos | 1 |
| RF-03 | El usuario autenticado ve el catálogo de cartas con nombre, juego, edición, rareza, estado, precio, stock e imagen. | Todos | 1 |
| RF-04 | El catálogo permite buscar y filtrar cartas. | Todos | 1 |
| RF-05 | Admin y Colaborador crean y editan cartas. | Admin, Colaborador | 1 |
| RF-06 | Solo Admin elimina cartas. | Admin | 1 |
| RF-07 | El Cliente agrega cartas al carrito, cambia cantidades (sin superar el stock) y las quita. | Cliente | 1 |
| RF-08 | Admin solicita un informe; el sistema responde de inmediato (202) y lo procesa en segundo plano. | Admin | 2 |
| RF-09 | Cada solicitud de informe queda registrada en la base de datos con el email del solicitante y la fecha. | Sistema | 2 |
| RF-10 | El sistema publica un aviso con el top 10 de cartas por precio y otro con las cartas de stock bajo (≤ 2). | Sistema | 2 |
| RF-11 | El sistema envía un correo al solicitante con las cartas de rareza Secreta y sus miniaturas. | Sistema | 2 |
| RF-12 | El Cliente confirma la compra del carrito. El sistema valida que las cartas existan y tengan stock, calcula el total con los precios de la base de datos y registra la compra como PENDIENTE. | Cliente | 3 |
| RF-13 | Al registrar una compra, la API publica el evento `compra.creada` en el tópico de Kafka `compras`. | Sistema | 3 |
| RF-14 | Un consumer (grupo `pagos-cobro`) autoriza el cobro de la compra (simulado) y deja el pago APROBADO o RECHAZADO. | Sistema | 3 |
| RF-15 | Otro consumer (grupo `pagos-inventario`) descuenta el stock de las cartas compradas, todo o nada; si falta stock marca SIN_STOCK. | Sistema | 3 |
| RF-16 | Si una parte del pago falla después de que la otra terminó, el sistema compensa: devuelve el stock o marca el cobro como REEMBOLSADO. | Sistema | 3 |
| RF-17 | La compra queda COMPLETADA cuando el cobro está aprobado y el stock descontado; RECHAZADA si alguna parte falla. | Sistema | 3 |
| RF-18 | Un consumer (grupo `logs`) envía cada evento del tópico a una Lambda, que lo guarda en DynamoDB. | Sistema | 3 |
| RF-19 | El Cliente ve "Mis compras": sus compras con fecha, cartas, total, estado general y estado del pago y del inventario, que se actualizan solos mientras se procesan. | Cliente | 3 |
| RF-20 | El equipo puede revisar el tópico, sus mensajes y los grupos de consumers en Kafka UI. | Equipo técnico | 3 |

## 2.2 Requerimientos no funcionales (RNF)

| ID | Categoría | Requerimiento | Cómo se cumple |
|---|---|---|---|
| RNF-01 | Seguridad | Toda petición a la API debe traer un JWT válido de Cognito. | Autorizador JWT en API Gateway (401 si falta) y OAuth2 Resource Server en el BFF. |
| RNF-02 | Seguridad | La API solo acepta tráfico que viene del API Gateway. | El Gateway agrega la cabecera `X-Secret-Gateway` (API Token); el `SecretGatewayFilter` responde 403 si no coincide. |
| RNF-03 | Seguridad | Autorización por rol en el servidor, no solo en la interfaz. | `@PreAuthorize` con los grupos de Cognito convertidos en roles. |
| RNF-04 | Seguridad | Ninguna credencial en el código ni en git. | GitHub Secrets, variables de entorno de Lambda, archivo `.env` generado en la EC2 por el deploy; `.gitignore` excluye `.env`, `.pem` y zips. |
| RNF-05 | Seguridad | El cliente no puede alterar precio ni comprador. | El BFF toma precios de la BD y el comprador del JWT (`email` / `sub`). |
| RNF-06 | Seguridad | Kafka y Kafka UI no quedan expuestos a internet. | Broker sin puerto publicado (red Docker interna); Kafka UI solo en `127.0.0.1` de la EC2, se accede por túnel SSH. |
| RNF-07 | Seguridad | Las tablas de Supabase no son accesibles por la API pública de Supabase. | RLS activado sin políticas en `report_requests`, `orders` y `order_items`. |
| RNF-08 | Rendimiento | La compra y el informe responden en menos de 2 s, sin esperar el procesamiento. | Respuesta 202 Accepted; el trabajo lo hacen consumers y Lambdas. |
| RNF-09 | Disponibilidad | Si Kafka no responde, la API falla rápido y avisa. | Productor con `max.block.ms=5000`; la compra queda en ERROR y el front muestra el mensaje (503). |
| RNF-10 | Confiabilidad | Un mensaje repetido no duplica efectos. | Idempotencia: `ON CONFLICT DO NOTHING` (informes), estado PENDIENTE + `SELECT … FOR UPDATE` (pagos), `attribute_not_exists(eventId)` (DynamoDB). |
| RNF-11 | Confiabilidad | Los mensajes que fallan se reintentan sin perderse. | SQS con 3 reintentos y DLQ (14 días); Kafka reentrega si el consumer no confirma el offset. |
| RNF-12 | Consistencia | El stock nunca queda negativo ni se descuenta a medias. | `UPDATE … WHERE stock >= cantidad` dentro de una transacción con savepoint (todo o nada). |
| RNF-13 | Escalabilidad | Agregar un consumidor nuevo no obliga a cambiar el productor. | Fan-out: SNS con suscripciones filtradas; Kafka con un grupo por consumer. |
| RNF-14 | Mantenibilidad | Código separado por capas y por responsabilidad. | Controller → Service → Repository / Client en el BFF; un archivo por consumer; una carpeta por Lambda. |
| RNF-15 | Despliegue | API, consumers y Lambdas se despliegan con CI/CD. | 3 workflows de GitHub Actions (BFF, TCGstore-Kafka, Lambdas). |
| RNF-16 | Observabilidad | Se puede seguir cada operación. | Logs de Docker en la EC2, CloudWatch Logs de las Lambdas, Kafka UI, logs de compras en DynamoDB. |
| RNF-17 | Costo | Uso dentro del crédito del Learner Lab. | Una EC2 t3.medium para API + Kafka; DynamoDB y Lambda de pago por uso; TTL de 30 días en los logs. |
| RNF-18 | Usabilidad | El cliente entiende el estado de su compra. | Estados en español con colores, detalle de pago e inventario, actualización automática cada 3 s. |
