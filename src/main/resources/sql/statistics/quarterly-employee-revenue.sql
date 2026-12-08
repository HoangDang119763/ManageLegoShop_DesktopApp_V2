SELECT e.id AS employee_id,
       COALESCE(SUM(CASE WHEN EXTRACT(QUARTER FROM i.created_at) = 1 THEN i.total_price - i.discount_amount ELSE 0 END), 0) AS quarter1,
       COALESCE(SUM(CASE WHEN EXTRACT(QUARTER FROM i.created_at) = 2 THEN i.total_price - i.discount_amount ELSE 0 END), 0) AS quarter2,
       COALESCE(SUM(CASE WHEN EXTRACT(QUARTER FROM i.created_at) = 3 THEN i.total_price - i.discount_amount ELSE 0 END), 0) AS quarter3,
       COALESCE(SUM(CASE WHEN EXTRACT(QUARTER FROM i.created_at) = 4 THEN i.total_price - i.discount_amount ELSE 0 END), 0) AS quarter4
FROM employee e
LEFT JOIN invoice i ON e.id = i.employee_id AND EXTRACT(YEAR FROM i.created_at) = :year
GROUP BY e.id
