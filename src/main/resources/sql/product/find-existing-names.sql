SELECT LOWER(TRIM(name)) FROM product WHERE LOWER(TRIM(name)) IN (:values)
