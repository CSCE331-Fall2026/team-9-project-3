-- Makes room for the Project 2 order history and speeds up order lookups.
-- Run this before db/seed-order-history.sql. Safe to run again: it only moves orders made in
-- Project 3 (created in 2026 or later) whose ids are still inside the Project 2 range.
--
-- Project 2 used order ids 1 to 91500 and order_item ids 1 to 235531. Orders saved while
-- building Project 3 also started at 1, so they move up by 91500 (order items by 235531),
-- and every row that points at them (order_item, payment, shared_cart) moves with them.

BEGIN;

CREATE TEMP TABLE moved_orders ON COMMIT DROP AS
  SELECT id AS old_id, id + 91500 AS new_id
  FROM orders
  WHERE id <= 91500 AND created_at >= '2026-01-01';

INSERT INTO orders (id, customer_id, store_id, order_type, status, total, discount,
  payment_method, created_at, updated_at)
SELECT m.new_id, o.customer_id, o.store_id, o.order_type, o.status, o.total, o.discount,
  o.payment_method, o.created_at, o.updated_at
FROM orders o JOIN moved_orders m ON m.old_id = o.id;

UPDATE order_item oi SET order_id = m.new_id FROM moved_orders m WHERE oi.order_id = m.old_id;
UPDATE payment p SET order_id = m.new_id FROM moved_orders m WHERE p.order_id = m.old_id;
UPDATE shared_cart sc SET order_id = m.new_id FROM moved_orders m WHERE sc.order_id = m.old_id;
DELETE FROM orders o USING moved_orders m WHERE o.id = m.old_id;

-- Order items of Project 3 orders whose ids are still inside the Project 2 range.
UPDATE order_item SET id = id + 235531 WHERE id <= 235531 AND order_id > 91500;

-- Tickets read items by order, and the sales summary filters orders by time.
CREATE INDEX IF NOT EXISTS order_item_order_id_idx ON order_item (order_id);
CREATE INDEX IF NOT EXISTS orders_created_at_idx ON orders (created_at);

COMMIT;
