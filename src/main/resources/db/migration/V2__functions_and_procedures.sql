-- Adapted from Data/postgresql/02_functions_procedures.sql; schema only, no business records.
CREATE PROCEDURE sp_CalculateMonthlyPayroll(
    IN p_employee_id INT,
    IN p_salary_period DATE
) LANGUAGE plpgsql AS $$
DECLARE
    -- 1. KHAI BÁO BIẾN (Tất cả mặc định là 0 để tránh NULL)
    v_base_salary DECIMAL(15,2) DEFAULT 0;
    v_standard_days INT DEFAULT 26;
    v_sundays INT DEFAULT 0;
    v_holidays INT DEFAULT 0;
    v_days_in_month INT DEFAULT 30;
    v_dependents INT DEFAULT 0;
    v_actual_days DECIMAL(10,2) DEFAULT 0;

    v_bhxh DECIMAL(15,2) DEFAULT 0;
    v_bhyt DECIMAL(15,2) DEFAULT 0;
    v_bhtn DECIMAL(15,2) DEFAULT 0;
    v_total_insurance DECIMAL(15,2) DEFAULT 0;
    v_has_bhxh VARCHAR(50);
    v_has_bhyt VARCHAR(50);
    v_has_bhtn VARCHAR(50);
    v_is_meal BOOLEAN;
    v_is_accommodation BOOLEAN;
    v_is_transport BOOLEAN;

    v_violation DECIMAL(15,2) DEFAULT 0;
    v_leave_fine DECIMAL(15,2) DEFAULT 0;
    v_allowance DECIMAL(15,2) DEFAULT 0;
    v_meal_amount DECIMAL(15,2) DEFAULT 0;
    v_accommodation_amount DECIMAL(15,2) DEFAULT 0;
    v_transport_amount DECIMAL(15,2) DEFAULT 0;
    
    v_ot_hours DECIMAL(10,2) DEFAULT 0;
    v_ot_money DECIMAL(15,2) DEFAULT 0;

    v_gross_income DECIMAL(15,2) DEFAULT 0;
    v_taxable_income DECIMAL(15,2) DEFAULT 0;
    v_tax_calc_basis DECIMAL(15,2) DEFAULT 0;
    v_tax_amount DECIMAL(15,2) DEFAULT 0;
    v_net_salary DECIMAL(15,2) DEFAULT 0;

BEGIN
    -- 2. LẤY THÔNG TIN NHÂN VIÊN (Dùng IFNULL để chặn NULL từ bảng)
    SELECT 
        COALESCE(p.wage, 0), COALESCE(e.num_dependents, 0),
        COALESCE(e.is_meal_support, false), COALESCE(e.is_accommodation_support, false), COALESCE(e.is_transportation_support, false),
        e.social_insurance_code, e.health_insurance_code, e.unemployment_insurance_code
    INTO 
        v_base_salary, v_dependents,
        v_is_meal, v_is_accommodation, v_is_transport,
        v_has_bhxh, v_has_bhyt, v_has_bhtn
    FROM employee e
    JOIN position p ON e.position_id = p.id
    WHERE e.id = p_employee_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Employee % has no payroll position', p_employee_id;
    END IF;

    -- 3. TÍNH TOÁN NGÀY CÔNG
    v_days_in_month := EXTRACT(DAY FROM (date_trunc('month', p_salary_period::timestamp) + INTERVAL '1 month - 1 day'));
    
    -- Đếm Chủ Nhật (Recursive CTE an toàn cho mọi tháng)
    WITH RECURSIVE days AS (
        SELECT p_salary_period::timestamp AS d
        UNION ALL
        SELECT d + INTERVAL '1 day' FROM days WHERE d + INTERVAL '1 day' <= (date_trunc('month', p_salary_period::timestamp) + INTERVAL '1 month - 1 day')
    )
    SELECT COUNT(*) INTO v_sundays FROM days WHERE EXTRACT(DOW FROM d) = 0;

    -- Đếm ngày lễ
    SELECT COUNT(*) INTO v_holidays FROM holiday 
    WHERE EXTRACT(MONTH FROM date) = EXTRACT(MONTH FROM p_salary_period) AND EXTRACT(YEAR FROM date) = EXTRACT(YEAR FROM p_salary_period) AND EXTRACT(DOW FROM date) <> 0;

    -- Ngày công chuẩn (Thường từ 24-26 ngày)
    v_standard_days := GREATEST(1, v_days_in_month - v_sundays - v_holidays);

    -- Ngày công thực tế & Giờ OT
    SELECT 
        COALESCE(COUNT(DISTINCT DATE(check_in)), 0), 
        COALESCE(SUM(ot_hours), 0)
    INTO v_actual_days, v_ot_hours
    FROM time_sheet
    WHERE employee_id = p_employee_id 
    AND EXTRACT(MONTH FROM check_in) = EXTRACT(MONTH FROM p_salary_period) AND EXTRACT(YEAR FROM check_in) = EXTRACT(YEAR FROM p_salary_period);

    -- Tiền OT (Lương/Ngày chuẩn/8 tiếng * giờ * 1.5)
    v_ot_money := (v_base_salary / v_standard_days / 8) * v_ot_hours * 1.5;

    -- 4. PHỤ CẤP & PHẠT
    IF v_is_meal THEN SELECT COALESCE((SELECT amount FROM allowance WHERE id = 1), 0) INTO v_meal_amount; END IF;
    IF v_is_accommodation THEN SELECT COALESCE((SELECT amount FROM allowance WHERE id = 2), 0) INTO v_accommodation_amount; END IF;
    IF v_is_transport THEN SELECT COALESCE((SELECT amount FROM allowance WHERE id = 3), 0) INTO v_transport_amount; END IF;
    
    -- Nếu không đủ 1/2 ngày công thì không có phụ cấp
	IF v_actual_days < (v_standard_days / 2.0) THEN
		v_allowance := 0;
	ELSE
		v_allowance := v_meal_amount + v_accommodation_amount + v_transport_amount;
	END IF;

    SELECT COALESCE(SUM(amount), 0) INTO v_violation FROM fine 
    WHERE employee_id = p_employee_id AND EXTRACT(MONTH FROM created_at) = EXTRACT(MONTH FROM p_salary_period) AND EXTRACT(YEAR FROM created_at) = EXTRACT(YEAR FROM p_salary_period);

    SELECT COALESCE(SUM(lt.fine_amount), 0) INTO v_leave_fine FROM leave_request lr
    JOIN leave_type lt ON lr.leave_type_id = lt.id
    WHERE lr.employee_id = p_employee_id AND lr.status_id = 21
    AND EXTRACT(MONTH FROM lr.start_date) = EXTRACT(MONTH FROM p_salary_period) AND EXTRACT(YEAR FROM lr.start_date) = EXTRACT(YEAR FROM p_salary_period);

    -- 5. BẢO HIỂM
    IF v_actual_days >= (v_standard_days / 2.0) THEN
        IF v_has_bhxh IS NOT NULL AND v_has_bhxh <> '0' THEN v_bhxh := v_base_salary * 0.08; END IF;
        IF v_has_bhyt IS NOT NULL AND v_has_bhyt <> '0' THEN v_bhyt := v_base_salary * 0.015; END IF;
        IF v_has_bhtn IS NOT NULL AND v_has_bhtn <> '0' THEN v_bhtn := v_base_salary * 0.01; END IF;
    END IF;
    v_total_insurance := v_bhxh + v_bhyt + v_bhtn;

    -- 6. TÍNH TOÁN LƯƠNG & THUẾ (CHẶN SỐ ÂM & NULL)
    
    -- Gross = (Lương/Ngày chuẩn * Ngày thực) + OT + Phụ cấp - Phạt nghỉ
    v_gross_income := GREATEST(0, ((v_base_salary / v_standard_days) * v_actual_days) + v_ot_money + v_allowance - v_leave_fine);

    -- Thu nhập chịu thuế (Taxable) = Gross - Tiền ăn (Miễn thuế)
    v_taxable_income := GREATEST(0, v_gross_income - v_meal_amount);

    -- Thu nhập tính thuế (Sau giảm trừ)
    v_tax_calc_basis := GREATEST(0, v_taxable_income - v_total_insurance - (11000000 + v_dependents * 4400000));

    -- Biểu thuế lũy tiến TNCN (Cập nhật đầy đủ 7 bậc)
    IF v_tax_calc_basis > 0 THEN
        IF v_tax_calc_basis <= 5000000 THEN 
            v_tax_amount := v_tax_calc_basis * 0.05;
        ELSIF v_tax_calc_basis <= 10000000 THEN 
            v_tax_amount := (v_tax_calc_basis * 0.1) - 250000;
        ELSIF v_tax_calc_basis <= 18000000 THEN 
            v_tax_amount := (v_tax_calc_basis * 0.15) - 750000;
        ELSIF v_tax_calc_basis <= 32000000 THEN 
            v_tax_amount := (v_tax_calc_basis * 0.2) - 1650000;
        ELSIF v_tax_calc_basis <= 52000000 THEN 
            v_tax_amount := (v_tax_calc_basis * 0.25) - 3250000;
        -- Thêm nấc 6: Từ trên 52tr đến 80tr
        ELSIF v_tax_calc_basis <= 80000000 THEN 
            v_tax_amount := (v_tax_calc_basis * 0.3) - 5850000;
        -- Thêm nấc 7: Trên 80tr
        ELSE 
            v_tax_amount := (v_tax_calc_basis * 0.35) - 9850000;
        END IF;
    END IF;

    -- NET = Gross - Bảo hiểm - Thuế - Phạt vi phạm
    v_net_salary := v_gross_income - v_total_insurance - v_tax_amount + v_violation;

    -- 7. LƯU DỮ LIỆU
    INSERT INTO payroll_history (
        employee_id, salary_period, base_salary, standard_work_days, actual_work_days,
        bhxh_amount, bhyt_amount, bhtn_amount, total_insurance,
        violation_amount, total_allowance, overtime_amount,
        taxable_income, tax_amount, net_salary
    )
    VALUES (
        p_employee_id, p_salary_period, v_base_salary, v_standard_days, v_actual_days,
        v_bhxh, v_bhyt, v_bhtn, v_total_insurance,
        (v_violation + v_leave_fine), v_allowance, v_ot_money,
        v_taxable_income, v_tax_amount, v_net_salary
    )
    ON CONFLICT (employee_id, salary_period) DO UPDATE SET
        base_salary = EXCLUDED.base_salary,
        standard_work_days = EXCLUDED.standard_work_days,
        actual_work_days = EXCLUDED.actual_work_days,
        bhxh_amount = EXCLUDED.bhxh_amount,
        bhyt_amount = EXCLUDED.bhyt_amount,
        bhtn_amount = EXCLUDED.bhtn_amount,
        total_insurance = EXCLUDED.total_insurance,
        violation_amount = EXCLUDED.violation_amount,
        total_allowance = EXCLUDED.total_allowance,
        overtime_amount = EXCLUDED.overtime_amount,
        taxable_income = EXCLUDED.taxable_income,
        tax_amount = EXCLUDED.tax_amount,
        net_salary = EXCLUDED.net_salary;

END;
$$;

CREATE PROCEDURE sp_RunAllPayroll() LANGUAGE plpgsql AS $$
DECLARE
    employee_id integer;
    period date := (date_trunc('month', CURRENT_DATE::timestamp) - INTERVAL '1 month')::date;
BEGIN
    FOR employee_id IN SELECT id FROM employee WHERE status_id <> 2 ORDER BY id LOOP
        CALL sp_CalculateMonthlyPayroll(employee_id, period);
    END LOOP;
END;
$$;

CREATE PROCEDURE sp_SyncEmploymentChanges() LANGUAGE plpgsql AS $$
DECLARE
    approved integer;
    effective integer;
BEGIN
    SELECT id INTO approved FROM status
    WHERE name = 'Approved' AND type = 'EMPLOYMENT_HISTORY' LIMIT 1;
    SELECT id INTO effective FROM status
    WHERE name = 'Effective' AND type = 'EMPLOYMENT_HISTORY' LIMIT 1;
    IF approved IS NULL OR effective IS NULL THEN
        RETURN;
    END IF;

    UPDATE employee e
    SET department_id = h.department_id, position_id = h.position_id, updated_at = NOW()
    FROM (
        SELECT DISTINCT ON (employee_id) employee_id, department_id, position_id
        FROM employment_history
        WHERE status_id = approved AND effective_date <= CURRENT_DATE
        ORDER BY employee_id, effective_date DESC, id DESC
    ) h
    WHERE e.id = h.employee_id
      AND (e.department_id <> h.department_id OR e.position_id <> h.position_id);

    UPDATE employment_history SET status_id = effective
    WHERE status_id = approved AND effective_date <= CURRENT_DATE;
END;
$$;
