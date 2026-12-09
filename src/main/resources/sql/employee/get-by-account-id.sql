SELECT e.*, a.role_id FROM employee e LEFT JOIN account a ON e.account_id = a.id WHERE e.account_id = ? LIMIT 1
