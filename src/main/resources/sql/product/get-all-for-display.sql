SELECT p.*, c.name as category_name, s.description as status_description FROM product p LEFT JOIN category c ON p.category_id = c.id LEFT JOIN status s ON p.status_id = s.id ORDER BY p.id
