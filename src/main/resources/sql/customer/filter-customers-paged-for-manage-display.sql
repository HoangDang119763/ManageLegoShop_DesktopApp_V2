SELECT c.id, c.first_name, c.last_name, c.phone, c.address, c.date_of_birth, c.status_id, s.description as status_description, c.updated_at, COUNT(*) OVER() as total_count FROM customer c LEFT JOIN status s ON c.status_id = s.id WHERE (? = '' OR (    CAST(c.id AS TEXT) LIKE ?     OR LOWER(c.first_name) LIKE ?     OR LOWER(c.last_name) LIKE ?     OR LOWER(CONCAT(c.first_name, ' ', c.last_name)) LIKE ?)) AND (? = -1 OR c.status_id = ?)
ORDER BY c.id ASC
LIMIT ? OFFSET ?
