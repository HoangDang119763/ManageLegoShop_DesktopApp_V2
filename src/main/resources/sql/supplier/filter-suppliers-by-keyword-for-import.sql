SELECT id, name, phone, address FROM supplier WHERE (? = -1 OR status_id = ?) AND (? = '' OR (    LOWER(name) LIKE ?     OR phone LIKE ?))
ORDER BY id ASC
