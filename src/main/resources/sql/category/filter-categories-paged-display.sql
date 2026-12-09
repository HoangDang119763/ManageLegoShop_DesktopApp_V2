SELECT c.id, c.name, c.status_id, s.description AS status_description,
       c.created_at, c.updated_at, COUNT(*) OVER() AS total_count
FROM category c
LEFT JOIN status s ON c.status_id = s.id
WHERE (:statusId = -1 OR c.status_id = :statusId)
  AND (CAST(c.id AS TEXT) LIKE :pattern OR LOWER(c.name) LIKE :pattern)
ORDER BY c.id
