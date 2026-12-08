package com.legoshop.repository;

import com.legoshop.repository.jdbc.LegacyConnectionBridge;

import com.legoshop.dto.ModuleDTO;
import java.sql.*;

public class ModuleRepository extends BaseRepository<ModuleDTO, Integer> {
    public static final ModuleRepository INSTANCE = new ModuleRepository();

    private ModuleRepository() {
        super(LegacyConnectionBridge.getInstance().getConnectionFactory(), "module", "id");
    }

    public static ModuleRepository getInstance() {
        return INSTANCE;
    }

    @Override
    protected ModuleDTO mapResultSetToObject(ResultSet resultSet) throws SQLException {
        return new ModuleDTO(
                resultSet.getInt("id"),
                resultSet.getString("name")
        );
    }

    @Override
    protected boolean shouldUseGeneratedKeys() {
        return true; // ID là AUTO_INCREMENT
    }

    @Override
    protected void setGeneratedKey(ModuleDTO obj, ResultSet generatedKeys) throws SQLException {
        obj.setId(generatedKeys.getInt(1));
    }

    @Override
    protected String getInsertQuery() {
        return "(name) VALUES (?)";
    }

    @Override
    protected void setInsertParameters(PreparedStatement statement, ModuleDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
    }

    @Override
    protected String getUpdateQuery() {
        return "SET name = ? WHERE id = ?";
    }

    @Override
    protected void setUpdateParameters(PreparedStatement statement, ModuleDTO obj) throws SQLException {
        statement.setString(1, obj.getName());
        statement.setInt(2, obj.getId());
    }
}
