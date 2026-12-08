package FACTORY;

import INTERFACE.ConnectionFactory;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class ConnectionFactoryImpl implements ConnectionFactory {
    private static HikariDataSource dataSource;

    private static synchronized HikariDataSource pool() throws SQLException {
        if (dataSource == null) {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lego_shop"));
            config.setUsername(System.getenv().getOrDefault("DB_USERNAME", "lego_app"));
            config.setPassword(System.getenv("DB_PASSWORD"));
            config.addDataSourceProperty("escapeSyntaxCallMode", "callIfNoReturn");
            config.setMaximumPoolSize(15);
            config.setMinimumIdle(3);
            config.setConnectionTimeout(10000);
            config.setLeakDetectionThreshold(60000);
            try {
                dataSource = new HikariDataSource(config);
            } catch (RuntimeException e) {
                throw new SQLException("Unable to initialize PostgreSQL connection pool", e);
            }
        }
        return dataSource;
    }

    @Override
    public Connection newConnection() throws SQLException {
        return pool().getConnection();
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

    public static synchronized void shutdown() {
        if (dataSource != null) {
            dataSource.close();
        }
    }
}
