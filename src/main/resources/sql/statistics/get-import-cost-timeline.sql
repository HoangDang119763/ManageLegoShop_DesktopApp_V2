SELECT %s AS period_label,
       COALESCE(SUM(i.total_price), 0) AS cost,
       COUNT(*) AS import_count
FROM import i
WHERE i.created_at >= ? AND i.created_at < CAST(? AS date) + INTERVAL '1 day'
GROUP BY %s
ORDER BY %s
