package com.legoshop.repository;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.StatusDTO;
import java.sql.*;

public class StatusRepository extends BaseRepository<StatusDTO, Integer> {
    public static final StatusRepository INSTANCE = new StatusRepository();

    private StatusRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "status", "id");
    }

    public static StatusRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected StatusDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new StatusDTO(
                resultSet.getInt("id"),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getString("type"));
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true;
    }

    @Override
    protected void setGeneratedKey(StatusDTO obj, ResultSet generatedKeys) throws SQLException {
        if (generatedKeys.next()) {
            obj.setId(generatedKeys.getInt(1));
        }
    }

    @Override
    protected String getInsertQuery() {
        return "(name, description, type) VALUES (?, ?, ?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, StatusDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setString(2, obj.getDescription());
        statement.setString(3, obj.getType());
    }

    @Override
    protected String getUpdateQuery() {
        return "SET name = ?, description = ?, type = ? WHERE id = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, StatusDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setString(2, obj.getDescription());
        statement.setString(3, obj.getType());
        statement.setInt(4, obj.getId());
    }
}
