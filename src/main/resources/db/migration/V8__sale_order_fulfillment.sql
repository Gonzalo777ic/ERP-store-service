-- Sucursal y almacén de inventario desde los que se despacha un pedido de venta.
ALTER TABLE sale_orders ADD COLUMN IF NOT EXISTS branch_id bigint;
ALTER TABLE sale_orders ADD COLUMN IF NOT EXISTS warehouse_id bigint;
