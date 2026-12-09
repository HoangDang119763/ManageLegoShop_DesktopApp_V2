SELECT *, COUNT(*) OVER() as total_count FROM discount WHERE (? = '' OR code LIKE ? OR name LIKE ?) ORDER BY code DESC LIMIT ? OFFSET ?
