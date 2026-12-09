SELECT s.id, s.name, s.phone, s.address, s.email, s.status_id,
       st.description AS status_description, COUNT(*) OVER() AS total_count
FROM supplier s
LEFT JOIN status st ON s.status_id = st.id
WHERE (:statusId = -1 OR s.status_id = :statusId)
  AND (CAST(s.id AS TEXT) LIKE :pattern OR LOWER(s.name) LIKE :pattern
       OR s.phone LIKE :pattern OR LOWER(s.email) LIKE :pattern)
ORDER BY s.id
