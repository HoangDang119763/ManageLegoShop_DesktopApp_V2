SELECT COUNT(*) as count FROM product WHERE LOWER(TRIM(name)) = LOWER(TRIM(?))
