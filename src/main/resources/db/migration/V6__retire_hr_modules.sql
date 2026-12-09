-- Retire HR permissions and scheduled operations while retaining historical records.
DELETE FROM role_permission
WHERE permission_id IN (
    SELECT id FROM permission
    WHERE module_id BETWEEN 11 AND 19
       OR permission_key IN ('EMPLOYEE_PAYROLLINFO_VIEW', 'EMPLOYEE_PAYROLLINFO_UPDATE')
);

DELETE FROM permission
WHERE module_id BETWEEN 11 AND 19
   OR permission_key IN ('EMPLOYEE_PAYROLLINFO_VIEW', 'EMPLOYEE_PAYROLLINFO_UPDATE');

DELETE FROM module WHERE id BETWEEN 11 AND 19;

DROP PROCEDURE IF EXISTS sp_RunAllPayroll();
DROP PROCEDURE IF EXISTS sp_CalculateMonthlyPayroll(integer, date);
DROP PROCEDURE IF EXISTS sp_SyncEmploymentChanges();
