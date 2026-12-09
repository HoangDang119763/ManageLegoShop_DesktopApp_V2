SELECT DISTINCT p.module_id FROM role_permission rp JOIN permission p ON rp.permission_id = p.id WHERE rp.role_id = ?
