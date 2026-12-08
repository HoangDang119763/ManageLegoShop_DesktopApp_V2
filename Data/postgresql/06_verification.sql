-- Per-table counts for comparison with the source snapshot.
SELECT format('SELECT %L AS table_name, count(*) AS rows FROM %I.%I;',
              tablename, schemaname, tablename)
FROM pg_tables WHERE schemaname = current_schema()
ORDER BY tablename
\gexec

SELECT 'accounts' AS metric, count(*) AS rows, NULL::numeric AS amount FROM account
UNION ALL SELECT 'products', count(*), sum(stock_quantity) FROM product
UNION ALL SELECT 'invoice', count(*), sum(total_price - coalesce(discount_amount, 0)) FROM invoice
UNION ALL SELECT 'import', count(*), sum(total_price) FROM import
UNION ALL SELECT 'payroll', count(*), sum(net_salary) FROM payroll_history
UNION ALL SELECT 'attendance', count(*), NULL FROM time_sheet
UNION ALL SELECT 'permission mappings', count(*), NULL FROM role_permission;

SELECT conrelid::regclass AS table_name, conname
FROM pg_constraint WHERE contype IN ('p', 'f') AND NOT convalidated;

SELECT schemaname, sequencename, start_value, last_value
FROM pg_sequences WHERE schemaname = current_schema() ORDER BY sequencename;
