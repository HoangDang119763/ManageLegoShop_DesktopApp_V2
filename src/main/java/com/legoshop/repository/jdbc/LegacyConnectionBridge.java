package com.legoshop.repository.jdbc;

import com.legoshop.repository.jdbc.ConnectionFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

public class LegacyConnectionBridge {
    private volatile ConnectionFactory connectionFactory;
    private volatile NamedParameterJdbcTemplate namedJdbc;
    private static final LegacyConnectionBridge INSTANCE = new LegacyConnectionBridge();

    private LegacyConnectionBridge() {
    }

    public static void configure(ConnectionFactory factory) {
        INSTANCE.connectionFactory = java.util.Objects.requireNonNull(factory);
    }

    public static void configureJdbc(NamedParameterJdbcTemplate jdbc) {
        INSTANCE.namedJdbc = java.util.Objects.requireNonNull(jdbc);
    }

    public NamedParameterJdbcTemplate namedJdbc() {
        if (namedJdbc == null) {
            throw new IllegalStateException("Spring JDBC has not been initialized");
        }
        return namedJdbc;
    }

    public static LegacyConnectionBridge getInstance() {
        return INSTANCE;
    }

    public ConnectionFactory getConnectionFactory() {
        if (connectionFactory == null) {
            throw new IllegalStateException("Database connection factory has not been initialized by Spring");
        }
        return connectionFactory;
    }
}
