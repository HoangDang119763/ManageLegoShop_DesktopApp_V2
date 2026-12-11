SELECT s.id, s.name, s.phone, s.address, s.email, s.status_id,
       st.description AS status_description, COUNT(*) OVER() AS total_count
FROM supplier s
LEFT JOIN status st ON s.status_id = st.id
WHERE (:statusId = -1 OR s.status_id = :statusId)
  AND (CAST(s.id AS TEXT) LIKE :pattern OR LOWER(s.name) LIKE :pattern
       OR s.phone LIKE :pattern OR LOWER(COALESCE(s.email, '')) LIKE :pattern)
  AND (:addressFilter = '' OR LOWER(COALESCE(s.address, '')) LIKE :addressPattern)
  AND (
      :importHistory = 0
      OR (:importHistory = 1 AND EXISTS (SELECT 1 FROM import imp WHERE imp.supplier_id = s.id))
      OR (:importHistory = 2 AND NOT EXISTS (SELECT 1 FROM import imp WHERE imp.supplier_id = s.id))
  )
  AND (
      :emailFilter = 0
      OR (:emailFilter = 1 AND s.email IS NOT NULL AND TRIM(s.email) <> '')
      OR (:emailFilter = 2 AND (s.email IS NULL OR TRIM(s.email) = ''))
  )
ORDER BY s.id
