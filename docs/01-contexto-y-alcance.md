# 1. Contexto, levantamiento del problema y alcance

## 1.1 Contexto

**TCG Store** es una tienda en línea de cartas coleccionables (Trading Card Games: Pokémon, Magic: The Gathering, Yu-Gi-Oh!, Digimon, One Piece). Vende cartas sueltas, cada una con su juego, edición, rareza, estado físico, precio y stock.

El proyecto se construyó en tres entregas del curso Cloud Native, sobre la misma base:

| Entrega | Qué se agregó |
|---|---|
| Evaluación 1 | Front React en Vercel, login con Amazon Cognito (3 roles), API Gateway con autorizador JWT, API Spring Boot en EC2 desplegada con GitHub Actions, base de datos PostgreSQL en Supabase. |
| Evaluación 2 | Informes asíncronos: el BFF publica en Amazon SNS, que reparte a 4 colas SQS; 4 Lambdas registran la solicitud, generan el informe, alertan stock bajo y envían un correo. |
| Evaluación 3 | Compras con Apache Kafka en la EC2: 2 consumers procesan el pago (cobro e inventario), 1 consumer envía cada evento a una Lambda que lo guarda en DynamoDB. El cliente ve sus compras en "Mis compras". |

## 1.2 Levantamiento del problema

Una tienda de cartas pequeña suele trabajar con planillas y mensajes: el inventario se desactualiza, no hay registro de quién vendió qué, y cada cliente tiene que preguntar por su pedido. Los problemas concretos que resuelve el sistema:

1. **Inventario disperso.** No hay un catálogo único con precio y stock al día. → Catálogo central en PostgreSQL, editable por el personal según su rol.
2. **Acceso sin control.** Cualquiera con la planilla puede cambiar precios. → Login con Cognito y 3 roles; la API valida el JWT y el rol en cada operación.
3. **Reportes manuales.** El dueño arma a mano las cartas más valiosas y las que hay que reponer. → Informe asíncrono con un clic: top de cartas, alerta de stock bajo y correo con las cartas Secretas.
4. **Ventas que bloquean.** Si el cobro o el descuento de stock son lentos o fallan, el cliente se queda esperando y el inventario queda inconsistente. → La compra se registra al instante y se procesa en segundo plano con Kafka; cada parte (cobro, inventario) es independiente, idempotente y se compensa si la otra falla.
5. **Sin trazabilidad.** No queda registro de lo que pasó con cada venta. → Cada evento de compra se guarda como log en DynamoDB.

## 1.3 Objetivos

- Ofrecer un catálogo y una compra en línea segura para los clientes.
- Separar responsabilidades por rol (Admin, Colaborador, Cliente).
- Procesar las tareas lentas (informes, pagos, registros) de forma **asíncrona**, sin bloquear al usuario.
- Desplegar todo en la nube con **CI/CD** y sin credenciales en el código.

## 1.4 Roles y alcance de cada uno

Los roles son grupos del User Pool de Cognito. El front oculta lo que el rol no puede hacer, pero quien **realmente** protege es el BFF (`@PreAuthorize`).

| Rol | Puede | No puede |
|---|---|---|
| **Admin** | Ver catálogo; crear, editar y **eliminar** cartas; ver estadísticas del inventario; **generar informes** (aviso + alerta de stock + correo). | Comprar (no tiene carrito). |
| **Colaborador** | Ver catálogo; crear y editar cartas (inventario). | Eliminar cartas, generar informes, comprar. |
| **Cliente** | Ver catálogo; usar el carrito; **confirmar compras**; ver **"Mis compras"** con su estado. | Editar el catálogo, ver compras de otros usuarios, generar informes. |

## 1.5 Alcance

**Incluido**
- Catálogo de cartas con búsqueda y filtros.
- CRUD de cartas según rol.
- Informes asíncronos (Evaluación 2).
- Compra del carrito, procesamiento del pago en dos partes (cobro simulado e inventario), listado de compras del cliente.
- Registro (log) de cada evento de compra en DynamoDB, consultable desde la consola de AWS.
- Monitoreo de Kafka con Kafka UI.
- Despliegue con GitHub Actions de la API, los consumers y las Lambdas.

**Fuera de alcance**
- Pasarela de pago real: el cobro es **simulado** (se rechazan compras sobre USD 10.000, regla configurable con `PAYMENT_LIMIT`).
- Envío físico, facturación electrónica, devoluciones solicitadas por el cliente.
- Alta disponibilidad: una sola EC2 y un broker Kafka (entorno académico, AWS Learner Lab).

## 1.6 Restricciones del entorno

- **AWS Academy Learner Lab** (región us-east-1): no permite crear roles IAM (se usa `LabRole` / `LabInstanceProfile`) y las credenciales caducan en cada sesión.
- La base SQL es **Supabase** (PostgreSQL administrado fuera de AWS).
- El correo y los avisos usan la **API del profesor** (correo vía Resend).
