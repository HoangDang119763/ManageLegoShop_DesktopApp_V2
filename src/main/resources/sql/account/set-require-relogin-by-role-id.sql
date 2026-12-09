UPDATE account a SET require_relogin = ? FROM employee e WHERE a.id = e.account_id AND a.role_id = ?
