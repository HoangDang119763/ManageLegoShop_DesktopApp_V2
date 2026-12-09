package com.legoshop.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Manages client-side PostgreSQL connection configuration (.env) and optional
 * automatic database + schema + seed bootstrapping for packaged desktop builds.
 */
public final class DatabaseConfigStore {

    private static final Path ENV_PATH = Path.of(".env");
    private static final Pattern JDBC_PATTERN = Pattern.compile("^jdbc:postgresql://([^:/]+)(?::(\\d+))?/([^?]+).*$");
    private static final String REQUIRED_SYSTEM_DATA_SCRIPT = "/db/bootstrap/00_required_system_data.sql";
    private static final List<String> BOOTSTRAP_SCRIPTS = List.of(
            "/db/bootstrap/01_schema.sql",
            "/db/bootstrap/03_triggers.sql",
            "/db/bootstrap/04_seed_data.sql",
            "/db/bootstrap/05_sync_identity.sql"
    );

    public record DbSettings(String host, String port, String database, String username, String password) {
        public String jdbcUrl() {
            return "jdbc:postgresql://" + host.trim() + ":" + port.trim() + "/" + database.trim();
        }

        public String maintenanceJdbcUrl() {
            return "jdbc:postgresql://" + host.trim() + ":" + port.trim() + "/postgres";
        }

        public boolean isComplete() {
            return notBlank(host) && notBlank(port) && notBlank(database)
                    && notBlank(username) && password != null && !password.isBlank();
        }
    }

    private DatabaseConfigStore() {
    }

    public static DbSettings load() {
        Map<String, String> values = readEnvFile();
        String url = firstNonBlank(values.get("DB_URL"), System.getenv("DB_URL"), "jdbc:postgresql://localhost:5432/lego_shop");
        String user = firstNonBlank(values.get("DB_USERNAME"), System.getenv("DB_USERNAME"), "postgres");
        String pass = firstNonBlank(values.get("DB_PASSWORD"), System.getenv("DB_PASSWORD"), "");

        String host = "localhost";
        String port = "5432";
        String db = "lego_shop";
        Matcher m = JDBC_PATTERN.matcher(url);
        if (m.matches()) {
            host = m.group(1);
            port = m.group(2) != null ? m.group(2) : "5432";
            db = m.group(3);
        }
        return new DbSettings(host, port, db, user, pass);
    }

    public static void save(DbSettings settings) throws IOException {
        Map<String, String> values = readEnvFile();
        values.put("DB_URL", settings.jdbcUrl());
        values.put("DB_USERNAME", settings.username().trim());
        values.put("DB_PASSWORD", settings.password());

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            sb.append(entry.getKey()).append('=').append(entry.getValue()).append(System.lineSeparator());
        }
        Files.writeString(ENV_PATH, sb.toString(), StandardCharsets.UTF_8);
    }

    public static boolean isConnectionReady() {
        DbSettings settings = load();
        if (!settings.isComplete()) {
            return false;
        }
        try {
            testConnection(settings);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void testConnection(DbSettings settings) throws Exception {
        DriverManager.setLoginTimeout(4);
        try (Connection conn = DriverManager.getConnection(
                settings.jdbcUrl(), settings.username().trim(), settings.password())) {
            if (!conn.isValid(3)) {
                throw new IllegalStateException("Kết nối không hợp lệ.");
            }
        }
    }

    public static void ensureDatabaseAndSchema(DbSettings settings, boolean includeSeedData) throws Exception {
        String dbName = settings.database().trim();
        if (!dbName.matches("^[a-zA-Z0-9_]+$")) {
            throw new IllegalArgumentException("Tên database chỉ được chứa chữ cái, số và dấu gạch dưới (_).");
        }

        DriverManager.setLoginTimeout(5);

        // 1. Create database if it does not exist
        try (Connection maintConn = DriverManager.getConnection(
                settings.maintenanceJdbcUrl(), settings.username().trim(), settings.password())) {
            boolean exists;
            try (PreparedStatement ps = maintConn.prepareStatement("SELECT 1 FROM pg_database WHERE datname = ?")) {
                ps.setString(1, dbName);
                try (ResultSet rs = ps.executeQuery()) {
                    exists = rs.next();
                }
            }
            if (!exists) {
                try (Statement st = maintConn.createStatement()) {
                    st.execute("CREATE DATABASE \"" + dbName + "\"");
                }
            }
        }

        // 2. Check if schema is already initialized
        try (Connection appConn = DriverManager.getConnection(
                settings.jdbcUrl(), settings.username().trim(), settings.password())) {
            boolean hasEmployeeTable = false;
            try (Statement st = appConn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT to_regclass('public.employee')")) {
                if (rs.next() && rs.getString(1) != null) {
                    hasEmployeeTable = true;
                }
            }
            if (hasEmployeeTable) {
                runRequiredSystemData(appConn);
                return;
            }

            // 3. Execute bundled bootstrap SQL scripts
            for (String scriptPath : BOOTSTRAP_SCRIPTS) {
                if (!includeSeedData && (scriptPath.contains("04_seed_data") || scriptPath.contains("05_sync_identity"))) {
                    continue;
                }
                String sql = readClasspathResource(scriptPath);
                if (sql != null && !sql.isBlank()) {
                    try (Statement st = appConn.createStatement()) {
                        st.execute(sql);
                    }
                }
            }
            runRequiredSystemData(appConn);
        }
    }

    /**
     * Self-heals mandatory system records (statuses, modules, permissions, Admin role/account/employee,
     * default category #1, walk-in customer #1) on every startup without touching existing user data.
     */
    public static void ensureMandatorySystemData() {
        DbSettings settings = load();
        if (!settings.isComplete()) {
            return;
        }
        try (Connection conn = DriverManager.getConnection(
                settings.jdbcUrl(), settings.username().trim(), settings.password())) {
            boolean hasEmployeeTable = false;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT to_regclass('public.employee')")) {
                if (rs.next() && rs.getString(1) != null) {
                    hasEmployeeTable = true;
                }
            }
            if (!hasEmployeeTable) {
                // Schema tables were dropped — restore schema + triggers + required system data
                for (String scriptPath : List.of("/db/bootstrap/01_schema.sql", "/db/bootstrap/03_triggers.sql")) {
                    String sql = readClasspathResource(scriptPath);
                    if (sql != null && !sql.isBlank()) {
                        try (Statement st = conn.createStatement()) {
                            st.execute(sql);
                        }
                    }
                }
            }
            runRequiredSystemData(conn);
        } catch (Exception e) {
            System.err.println("Không thể kiểm tra/khôi phục dữ liệu hệ thống mặc định: " + e.getMessage());
        }
    }

    private static void runRequiredSystemData(Connection conn) throws Exception {
        String sql = readClasspathResource(REQUIRED_SYSTEM_DATA_SCRIPT);
        if (sql != null && !sql.isBlank()) {
            try (Statement st = conn.createStatement()) {
                st.execute(sql);
            }
        }
    }

    private static String readClasspathResource(String path) throws IOException {
        try (InputStream is = DatabaseConfigStore.class.getResourceAsStream(path)) {
            if (is == null) {
                return null;
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> readEnvFile() {
        Map<String, String> map = new LinkedHashMap<>();
        if (!Files.exists(ENV_PATH)) {
            return map;
        }
        try {
            for (String rawLine : Files.readAllLines(ENV_PATH, StandardCharsets.UTF_8)) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int idx = line.indexOf('=');
                if (idx > 0) {
                    map.put(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
                }
            }
        } catch (IOException ignored) {
        }
        return map;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (notBlank(v)) {
                return v.trim();
            }
        }
        return "";
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
