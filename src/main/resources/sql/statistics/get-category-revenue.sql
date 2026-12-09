SELECT
    c.name AS category_name,
    COALESCE(SUM(di.total_price), 0) AS revenue
FROM invoice i
JOIN detail_invoice di ON di.invoice_id = i.id
JOIN product p ON p.id = di.product_id
JOIN category c ON c.id = p.category_id
WHERE i.created_at >= ? AND i.created_at < CAST(? AS date) + INTERVAL '1 day'
  AND i.status_id = ?
GROUP BY c.id, c.name
ORDER BY revenue DESC;
