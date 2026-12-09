SELECT 1 FROM role_permission rp JOIN permission p ON rp.permission_id = p.id WHERE rp.role_id = ? AND p.permission_key = ? LIMIT 1
