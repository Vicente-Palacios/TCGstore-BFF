-- Tablas del módulo compras (Evaluación 3). Ejecutar UNA vez en Supabase:
-- Dashboard > SQL Editor > New query > pegar > Run. Es idempotente (se puede ejecutar de nuevo).
--
-- Las crea igual el BFF al arrancar (JPA ddl-auto=update), pero conviene crearlas antes porque
-- los consumers de pago las usan con SQL directo, y así además queda activado RLS.

-- Compra: la crea el BFF en estado PENDIENTE; cada consumer de pago completa su parte.
CREATE TABLE IF NOT EXISTS orders (
  id             varchar(36) PRIMARY KEY,         -- id de la compra (key del mensaje en Kafka)
  buyer          varchar(255),                    -- email del comprador (JWT de Cognito)
  buyer_id       varchar(255),                    -- "sub" de Cognito
  total          double precision,                -- calculado por el BFF con los precios de la BD
  status         varchar(20),                     -- PENDIENTE | COMPLETADA | RECHAZADA | ERROR
  payment_status varchar(20),                     -- consumer pago-cobro:      PENDIENTE | APROBADO | RECHAZADO | ANULADO | REEMBOLSADO
  stock_status   varchar(20),                     -- consumer pago-inventario: PENDIENTE | DESCONTADO | SIN_STOCK | NO_APLICA | DEVUELTO
  created_at     timestamp(6) with time zone,
  updated_at     timestamp(6) with time zone
);

CREATE INDEX IF NOT EXISTS orders_buyer_created_idx ON orders (buyer_id, created_at DESC);

-- Líneas de la compra: qué carta, cuántas unidades y a qué precio.
CREATE TABLE IF NOT EXISTS order_items (
  id         varchar(36) PRIMARY KEY,
  order_id   varchar(36) NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
  card_id    varchar(255),
  card_name  varchar(255),
  quantity   integer,
  unit_price double precision
);

CREATE INDEX IF NOT EXISTS order_items_order_idx ON order_items (order_id);

-- RLS activado y sin políticas: la API pública de Supabase (anon / authenticated) no puede leer
-- ni escribir estas tablas. El BFF y los consumers se conectan como "postgres" (dueño), que no se ve afectado.
ALTER TABLE orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE order_items ENABLE ROW LEVEL SECURITY;

-- Comprobación: últimas compras con su estado
SELECT id, buyer, total, status, payment_status, stock_status, created_at
FROM orders ORDER BY created_at DESC LIMIT 10;
