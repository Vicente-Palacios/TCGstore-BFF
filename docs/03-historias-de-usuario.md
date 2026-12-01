# 3. Historias de usuario

Formato: *Como* rol, *quiero* acción, *para* beneficio. Cada historia indica los RF que cubre y sus criterios de aceptación.

## Todos los roles

**HU-01 · Iniciar sesión** (RF-01, RF-02)
Como usuario de la tienda, quiero iniciar sesión con mi cuenta, para ver las opciones que corresponden a mi rol.
- Al pulsar "Entrar" voy al login de Cognito y vuelvo a la app autenticado.
- La barra superior muestra mi email y mi rol.
- El menú solo muestra las secciones de mi rol.

**HU-02 · Ver el catálogo** (RF-03, RF-04)
Como usuario autenticado, quiero ver y filtrar las cartas disponibles, para encontrar lo que busco.
- Veo nombre, juego, rareza, precio, stock e imagen de cada carta.
- Puedo buscar por nombre y filtrar.
- Sin sesión la API responde 401.

## Colaborador

**HU-03 · Mantener el inventario** (RF-05)
Como Colaborador, quiero crear y editar cartas, para mantener el catálogo al día.
- Puedo crear una carta con sus datos obligatorios (nombre, juego, precio, stock).
- Puedo editar una carta existente.
- Si intento eliminar, la API responde 403.

## Admin

**HU-04 · Eliminar cartas** (RF-06)
Como Admin, quiero eliminar cartas, para sacar del catálogo lo que ya no se vende.
- Solo el Admin ve el botón y la API solo se lo permite a él.

**HU-05 · Generar informe** (RF-08 a RF-11)
Como Admin, quiero pedir un informe con un clic, para conocer las cartas más valiosas y las que debo reponer sin esperar.
- La app responde al instante con un aviso verde (202).
- Llegan 2 avisos (top 10 por precio y stock bajo) y un correo con las cartas Secretas.
- La solicitud queda registrada con mi email y la fecha.

## Cliente

**HU-06 · Armar el carrito** (RF-07)
Como Cliente, quiero agregar cartas al carrito y ajustar cantidades, para preparar mi compra.
- No puedo pedir más unidades que el stock disponible.
- Veo el total del carrito.

**HU-07 · Confirmar la compra** (RF-12, RF-13)
Como Cliente, quiero confirmar mi carrito, para comprar las cartas.
- Al pulsar "Confirmar compra" el carrito se vacía y voy a "Mis compras" con la compra nueva destacada.
- Si una carta no tiene stock suficiente, veo un mensaje claro y la compra no se registra (409).
- El precio cobrado es el del catálogo, aunque alguien modifique la petición en el navegador.

**HU-08 · Seguir mis compras** (RF-14 a RF-17, RF-19)
Como Cliente, quiero ver el estado de mis compras, para saber si se aprobaron.
- Veo cada compra con fecha, cartas, total y estado: Procesando, Completada o Rechazada.
- Veo por separado el estado del pago y del inventario.
- Mientras una compra se procesa, la página se actualiza sola.
- Solo veo mis propias compras.

## Equipo técnico

**HU-09 · Trazabilidad de compras** (RF-18)
Como encargado de la tienda, quiero que cada evento de compra quede registrado, para auditar qué pasó con cada venta.
- En DynamoDB (`tcgstore-event-logs`) hay un registro por evento: compra creada, pago procesado, stock procesado.
- Un evento repetido no crea un registro duplicado.

**HU-10 · Monitorear Kafka** (RF-20)
Como desarrollador, quiero ver el tópico y los grupos de consumers, para verificar que los mensajes se procesan.
- En Kafka UI veo el tópico `compras` con 2 particiones, sus mensajes y los grupos `pagos-cobro`, `pagos-inventario` y `logs` sin retraso (lag 0).
