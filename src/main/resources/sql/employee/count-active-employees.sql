SELECT COUNT(*) AS cnt
FROM employee e
JOIN status s ON e.status_id = s.id
WHERE LOWER(s.type) = 'employee'
  AND LOWER(s.name) = 'active'
