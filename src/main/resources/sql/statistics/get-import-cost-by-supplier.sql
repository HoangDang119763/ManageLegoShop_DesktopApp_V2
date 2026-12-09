SELECT COALESCE(s.name, 'Không rõ') AS supplier_name,
       COALESCE(SUM(i.total_price), 0) AS cost
FROM import i
LEFT JOIN supplier s ON s.id = i.supplier_id
WHERE i.created_at >= ? AND i.created_at < CAST(? AS date) + INTERVAL '1 day'
GROUP BY i.supplier_id, s.name
ORDER BY cost DESC
LIMIT 10
