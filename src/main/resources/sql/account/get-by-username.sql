SELECT id, username, password, status_id, role_id, require_relogin FROM account WHERE LOWER(username) = LOWER(?) LIMIT 1
