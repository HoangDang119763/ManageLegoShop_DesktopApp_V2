SELECT COUNT(*) AS cnt
FROM employee
WHERE EXTRACT(MONTH FROM created_at) = ? AND EXTRACT(YEAR FROM created_at) = ?
