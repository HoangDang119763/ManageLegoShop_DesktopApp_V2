SELECT *, COUNT(*) OVER() as total_count FROM product WHERE (? = '' OR (CAST(id AS TEXT) LIKE ? OR name LIKE ?)) AND (? = -1 OR category_id = ?) AND (? = -1 OR status_id = ?) AND (? IS NULL OR selling_price >= ?) AND (? IS NULL OR selling_price <= ?) AND (? = 0 OR stock_quantity > 0)
ORDER BY id ASC
LIMIT ? OFFSET ?
