package com.legoshop.service;

import java.sql.Connection;
import java.sql.CallableStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import com.legoshop.repository.jdbc.LegacyConnectionBridge;

public class PayrollService {
    public boolean calculateMonthlySalary(int employeeId, String periodDate) {
        // periodDate format: "2026-02-01"
        String sql = "{CALL sp_CalculateMonthlyPayroll(?, ?)}";
        try (Connection conn = LegacyConnectionBridge.getInstance().getConnectionFactory().newConnection();
                CallableStatement cstmt = conn.prepareCall(sql)) {
            
            cstmt.setInt(1, employeeId);
            cstmt.setObject(2, LocalDate.parse(periodDate));
            cstmt.execute();
            
            return true;
        } catch (SQLException | DateTimeParseException e) {
            e.printStackTrace();
            return false;
        }
    }
}
