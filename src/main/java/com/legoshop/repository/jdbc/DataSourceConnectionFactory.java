package com.legoshop.repository.jdbc;

import com.legoshop.repository.jdbc.ConnectionFactory;
import javax.sql.DataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class DataSourceConnectionFactory implements ConnectionFactory {
    private final DataSource dataSource;

    public DataSourceConnectionFactory(DataSource dataSource) {
        this.dataSource = java.util.Objects.requireNonNull(dataSource);
    }

    @Override
    public Connection newConnection() throws SQLException {
        return dataSource.getConnection();
    }

    @Override
    public void closeConnection(Connection connection) throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }

    @Override
    public boolean isConnected(Connection connection) {
        try {
            return connection != null && !connection.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

}
