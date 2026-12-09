SELECT *, COUNT(*) OVER() as total_count FROM discount ORDER BY code DESC LIMIT ? OFFSET ?
