-- Las cotizaciones en borrador pasan a desglosar el impuesto incluido en el precio de lista.
-- Los pedidos confirmados o cancelados conservan los importes con los que se emitieron.
WITH priced AS (
    SELECT line.id,
           line.line_gross - line.line_discount - line.global_discount_share AS net,
           line.tax_rate
    FROM sale_order_lines line
    JOIN sale_orders sale_order ON sale_order.id = line.sale_order_id
    WHERE sale_order.status = 'DRAFT'
)
UPDATE sale_order_lines line
SET line_total = priced.net,
    base_amount = round(priced.net / (1 + priced.tax_rate), 2),
    tax_amount = priced.net - round(priced.net / (1 + priced.tax_rate), 2)
FROM priced
WHERE line.id = priced.id;

UPDATE sale_orders sale_order
SET total_amount = totals.total,
    base_amount = totals.base,
    tax_amount = totals.tax,
    version = sale_order.version + 1
FROM (
    SELECT sale_order_id,
           sum(line_total) AS total,
           sum(base_amount) AS base,
           sum(tax_amount) AS tax
    FROM sale_order_lines
    GROUP BY sale_order_id
) totals
WHERE sale_order.id = totals.sale_order_id
  AND sale_order.status = 'DRAFT'
  AND (sale_order.total_amount <> totals.total
       OR sale_order.base_amount <> totals.base
       OR sale_order.tax_amount <> totals.tax);
