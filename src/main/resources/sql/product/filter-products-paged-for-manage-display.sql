SELECT p.*, c.name as category_name, s.description as status_description, COUNT(*) OVER() as total_count FROM product p LEFT JOIN category c ON p.category_id = c.id LEFT JOIN status s ON p.status_id = s.id WHERE (? = '' OR (CAST(p.id AS TEXT) LIKE ? OR LOWER(p.name) LIKE ?)) AND (? = -1 OR p.category_id = ?) AND (? = -1 OR p.status_id = ?) AND (? IS NULL OR p.selling_price >= ?) AND (? IS NULL OR p.selling_price <= ?) AND (? = 0 OR (? = 1 AND p.stock_quantity > 0) OR (? = 2 AND p.stock_quantity <= 0))
ORDER BY p.id ASC
LIMIT ? OFFSET ?
