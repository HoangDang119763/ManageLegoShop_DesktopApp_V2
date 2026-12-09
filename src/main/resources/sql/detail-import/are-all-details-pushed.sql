SELECT COUNT(*) as total, SUM(CASE WHEN is_pushed = TRUE THEN 1 ELSE 0 END) as pushed FROM detail_import WHERE import_id = ?
