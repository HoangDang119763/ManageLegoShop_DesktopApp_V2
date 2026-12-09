SELECT di.product_id, p.name, di.quantity, di.price, di.total_price FROM detail_invoice di JOIN product p ON di.product_id = p.id WHERE di.invoice_id = ?
ORDER BY di.product_id ASC
