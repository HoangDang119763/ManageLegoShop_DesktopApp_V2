SELECT c.id, c.name, c.status_id, s.description AS status_description,
       c.created_at, c.updated_at, COUNT(*) OVER() AS total_count
FROM category c
LEFT JOIN status s ON c.status_id = s.id
WHERE (:statusId = -1 OR c.status_id = :statusId)
  AND (
      (:searchBy = 0 AND (CAST(c.id AS TEXT) LIKE :pattern OR LOWER(c.name) LIKE :pattern))
      OR (:searchBy = 1 AND CAST(c.id AS TEXT) LIKE :pattern)
      OR (:searchBy = 2 AND LOWER(c.name) LIKE :pattern)
  )
  AND (
      :usageFilter = 0
      OR (:usageFilter = 1 AND EXISTS (SELECT 1 FROM product p WHERE p.category_id = c.id))
      OR (:usageFilter = 2 AND NOT EXISTS (SELECT 1 FROM product p WHERE p.category_id = c.id))
  )
  AND (CAST(:createdFrom AS timestamp) IS NULL OR c.created_at >= CAST(:createdFrom AS timestamp))
  AND (CAST(:createdTo AS timestamp) IS NULL OR c.created_at < CAST(:createdTo AS timestamp))
ORDER BY c.id
