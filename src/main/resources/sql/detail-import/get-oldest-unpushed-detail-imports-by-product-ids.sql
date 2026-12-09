SELECT * FROM (  SELECT *, ROW_NUMBER() OVER (PARTITION BY product_id ORDER BY import_id ASC) as rn   FROM detail_import   WHERE product_id IN (
