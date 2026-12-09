SELECT p.id, p.name, p.stock_quantity, p.import_price, p.image_url, p.category_id, c.name as category_name, p.status_id, s.name as status_name, s.description as status_description FROM product p LEFT JOIN category c ON p.category_id = c.id LEFT JOIN status s ON p.status_id = s.id WHERE p.status_id != ?
ORDER BY p.id ASC
