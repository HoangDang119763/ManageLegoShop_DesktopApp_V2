SELECT
       p.id,
       p.name AS product_name,
       c.name AS category_name,
       COALESCE(SUM(CASE WHEN i.id IS NOT NULL THEN di.quantity ELSE 0 END), 0) AS total_quantity
   FROM
       product p
   JOIN
       category c ON p.category_id = c.id
   LEFT JOIN
       detail_invoice di ON di.product_id = p.id
   LEFT JOIN
       invoice i ON di.invoice_id = i.id AND i.created_at >= ? AND i.created_at < CAST(? AS date) + INTERVAL '1 day'
   GROUP BY
       p.id, p.name, c.name
   ORDER BY
       total_quantity DESC;
