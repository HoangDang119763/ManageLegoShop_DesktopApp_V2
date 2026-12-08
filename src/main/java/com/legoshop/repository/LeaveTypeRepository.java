package com.legoshop.repository;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.LeaveTypeDTO;
import java.sql.*;

public class LeaveTypeRepository extends BaseRepository<LeaveTypeDTO, Integer> {
    public static final LeaveTypeRepository INSTANCE = new LeaveTypeRepository();

    private LeaveTypeRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "leave_type", "id");
    }

    public static LeaveTypeRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected LeaveTypeDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new LeaveTypeDTO(
                resultSet.getInt("id"),
                resultSet.getString("name"),
                resultSet.getBigDecimal("fine_amount"));
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(LeaveTypeDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }

    @Override
    protected String getInsertQuery() {
        return "(name, fine_amount) VALUES (?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, LeaveTypeDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setObject(2, obj.getFineAmount());
    }

    @Override
    protected String getUpdateQuery() {
        return "SET name = ?, fine_amount = ? WHERE id = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, LeaveTypeDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setObject(2, obj.getFineAmount());
        statement.setInt(3, obj.getId());
    }
}
