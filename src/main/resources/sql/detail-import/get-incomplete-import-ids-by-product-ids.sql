SELECT DISTINCT di.product_id, di.import_id FROM detail_import di JOIN import i ON di.import_id = i.id WHERE di.product_id IN (
