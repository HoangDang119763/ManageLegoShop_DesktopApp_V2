SELECT
    %s AS period_label,
    COALESCE(SUM(i.total_price - i.discount_amount), 0) AS revenue,
    COUNT(*) AS invoice_count
FROM invoice i
WHERE i.created_at >= ? AND i.created_at < CAST(? AS date) + INTERVAL '1 day'
  AND i.status_id = ?
GROUP BY %s
ORDER BY %s;
