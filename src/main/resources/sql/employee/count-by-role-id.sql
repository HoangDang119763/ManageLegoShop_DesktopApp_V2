SELECT COUNT(*) FROM employee e INNER JOIN account a ON e.account_id = a.id WHERE a.role_id = ?
