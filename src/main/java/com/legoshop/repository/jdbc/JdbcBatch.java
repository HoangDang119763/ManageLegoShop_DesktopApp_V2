package com.legoshop.repository.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.function.Consumer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class JdbcBatch {
    public static final int SIZE = 250;
    private static volatile int importSize = SIZE;

    public static void configureImportSize(int size) {
        if (size <= 0 || size > 5000) {
            throw new IllegalArgumentException("IMPORT_BATCH_SIZE must be between 1 and 5000");
        }
        importSize = size;
    }

    public static int importSize() {
        return importSize;
    }

    private JdbcBatch() {
    }

    public static Set<String> lookupStrings(String path, Collection<String> candidates) {
        var values = new ArrayList<>(new HashSet<>(candidates));
        Set<String> matches = new HashSet<>();
        var jdbc = LegacyConnectionBridge.getInstance().namedJdbc();
        int size = importSize();
        for (int start = 0; start < values.size(); start += size) {
            var chunk = values.subList(start, Math.min(start + size, values.size()));
            matches.addAll(jdbc.queryForList(SqlLoader.sql(path), Map.of("values", chunk), String.class));
        }
        return matches;
    }

    public static void execute(PreparedStatement statement, int expectedRows) throws SQLException {
        int[] results = statement.executeBatch();
        statement.clearBatch();
        if (results.length != expectedRows) {
            throw new SQLException("Unexpected JDBC batch result count");
        }
        for (int result : results) {
            if (result != 1 && result != Statement.SUCCESS_NO_INFO) {
                throw new SQLException("A row in the insert batch was not written");
            }
        }
    }

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    public static <T> void read(ConnectionFactory factory, String sql, RowMapper<T> mapper,
            Consumer<T> sink) throws SQLException {
        try (Connection connection = factory.newConnection()) {
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setFetchSize(SIZE);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        sink.accept(mapper.map(rows));
                    }
                }
            }
            connection.commit();
        }
    }
}
