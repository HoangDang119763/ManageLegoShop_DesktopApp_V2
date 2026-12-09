-- =========================================================
-- Statistics verification queries (Business)
-- Scope:
-- 1) Invoice creation integrity
-- 2) Product quantity statistics (month/quarter/year)
-- 3) Profit statistics (month/quarter/year)
-- =========================================================

-- ---------------------------------------------------------
-- [A] Invoice creation integrity
-- ---------------------------------------------------------

-- A1. Verify invoice master and detail consistency
SELECT i.id,
       i.created_at,
       i.total_price AS invoice_total,
       COALESCE(SUM(di.total_price), 0) AS detail_total,
       (i.total_price - COALESCE(SUM(di.total_price), 0)) AS diff
FROM invoice i
LEFT JOIN detail_invoice di ON di.invoice_id = i.id
GROUP BY i.id, i.created_at, i.total_price
HAVING ABS(i.total_price - COALESCE(SUM(di.total_price), 0)) > 0.01
ORDER BY i.id DESC;

-- A2. Verify sold quantity > 0 and selling price >= 0
SELECT di.invoice_id, di.product_id, di.quantity, di.price, di.total_price
FROM detail_invoice di
WHERE di.quantity <= 0 OR di.price < 0 OR di.total_price < 0;

-- A3. Check invoice status distribution (Completed is required for statistics)
SELECT s.type, s.name, s.description, COUNT(*) AS total
FROM invoice i
JOIN status s ON s.id = i.status_id
GROUP BY s.type, s.name, s.description
ORDER BY total DESC;

-- ---------------------------------------------------------
-- [B] Product quantity statistics
-- ---------------------------------------------------------

-- B1. Month quantity
SELECT TO_CHAR(i.created_at, 'YYYY-MM') AS period_month,
       SUM(di.quantity) AS total_quantity
FROM invoice i
JOIN detail_invoice di ON di.invoice_id = i.id
WHERE i.status_id = (
    SELECT id FROM status
    WHERE type = 'INVOICE' AND LOWER(name) = 'completed'
    LIMIT 1
)
GROUP BY TO_CHAR(i.created_at, 'YYYY-MM')
ORDER BY period_month;

-- B2. Quarter quantity
SELECT CONCAT(EXTRACT(YEAR FROM i.created_at), '-Q', EXTRACT(QUARTER FROM i.created_at)) AS period_quarter,
       SUM(di.quantity) AS total_quantity
FROM invoice i
JOIN detail_invoice di ON di.invoice_id = i.id
WHERE i.status_id = (
    SELECT id FROM status
    WHERE type = 'INVOICE' AND LOWER(name) = 'completed'
    LIMIT 1
)
GROUP BY EXTRACT(YEAR FROM i.created_at), EXTRACT(QUARTER FROM i.created_at)
ORDER BY EXTRACT(YEAR FROM i.created_at), EXTRACT(QUARTER FROM i.created_at);

-- B3. Year quantity
SELECT EXTRACT(YEAR FROM i.created_at) AS period_year,
       SUM(di.quantity) AS total_quantity
FROM invoice i
JOIN detail_invoice di ON di.invoice_id = i.id
WHERE i.status_id = (
    SELECT id FROM status
    WHERE type = 'INVOICE' AND LOWER(name) = 'completed'
    LIMIT 1
)
GROUP BY EXTRACT(YEAR FROM i.created_at)
ORDER BY period_year;

-- ---------------------------------------------------------
-- [C] Profit statistics
-- Profit = Revenue - (ImportCost)
-- ---------------------------------------------------------

-- C1. Revenue by month
WITH revenue_month AS (
    SELECT TO_CHAR(i.created_at, 'YYYY-MM') AS period,
           SUM(i.total_price - i.discount_amount) AS revenue
    FROM invoice i
    WHERE i.status_id = (
        SELECT id FROM status
        WHERE type = 'INVOICE' AND LOWER(name) = 'completed'
        LIMIT 1
    )
    GROUP BY TO_CHAR(i.created_at, 'YYYY-MM')
),
import_month AS (
    SELECT TO_CHAR(im.created_at, 'YYYY-MM') AS period,
           SUM(im.total_price) AS import_cost
    FROM import im
    GROUP BY TO_CHAR(im.created_at, 'YYYY-MM')
)
SELECT p.period,
       COALESCE(r.revenue, 0) AS revenue,
       COALESCE(im.import_cost, 0) AS import_cost,
       COALESCE(im.import_cost, 0) AS total_cost,
       (COALESCE(r.revenue, 0) - COALESCE(im.import_cost, 0)) AS profit
FROM (
    SELECT period FROM revenue_month
    UNION
    SELECT period FROM import_month
) p
LEFT JOIN revenue_month r ON r.period = p.period
LEFT JOIN import_month im ON im.period = p.period
ORDER BY p.period;

-- C2. Quarter profit
WITH revenue_quarter AS (
    SELECT CONCAT(EXTRACT(YEAR FROM i.created_at), '-Q', EXTRACT(QUARTER FROM i.created_at)) AS period,
           SUM(i.total_price - i.discount_amount) AS revenue
    FROM invoice i
    WHERE i.status_id = (
        SELECT id FROM status
        WHERE type = 'INVOICE' AND LOWER(name) = 'completed'
        LIMIT 1
    )
    GROUP BY EXTRACT(YEAR FROM i.created_at), EXTRACT(QUARTER FROM i.created_at)
),
import_quarter AS (
    SELECT CONCAT(EXTRACT(YEAR FROM im.created_at), '-Q', EXTRACT(QUARTER FROM im.created_at)) AS period,
           SUM(im.total_price) AS import_cost
    FROM import im
    GROUP BY EXTRACT(YEAR FROM im.created_at), EXTRACT(QUARTER FROM im.created_at)
)
SELECT p.period,
       COALESCE(r.revenue, 0) AS revenue,
       COALESCE(im.import_cost, 0) AS import_cost,
       (COALESCE(r.revenue, 0) - COALESCE(im.import_cost, 0)) AS profit
FROM (
    SELECT period FROM revenue_quarter
    UNION
    SELECT period FROM import_quarter
) p
LEFT JOIN revenue_quarter r ON r.period = p.period
LEFT JOIN import_quarter im ON im.period = p.period
ORDER BY p.period;

-- C3. Year profit
WITH revenue_year AS (
    SELECT EXTRACT(YEAR FROM i.created_at) AS period,
           SUM(i.total_price - i.discount_amount) AS revenue
    FROM invoice i
    WHERE i.status_id = (
        SELECT id FROM status
        WHERE type = 'INVOICE' AND LOWER(name) = 'completed'
        LIMIT 1
    )
    GROUP BY EXTRACT(YEAR FROM i.created_at)
),
import_year AS (
    SELECT EXTRACT(YEAR FROM im.created_at) AS period,
           SUM(im.total_price) AS import_cost
    FROM import im
    GROUP BY EXTRACT(YEAR FROM im.created_at)
)
SELECT p.period,
       COALESCE(r.revenue, 0) AS revenue,
       COALESCE(im.import_cost, 0) AS import_cost,
       (COALESCE(r.revenue, 0) - COALESCE(im.import_cost, 0)) AS profit
FROM (
    SELECT period FROM revenue_year
    UNION
    SELECT period FROM import_year
) p
LEFT JOIN revenue_year r ON r.period = p.period
LEFT JOIN import_year im ON im.period = p.period
ORDER BY p.period;
