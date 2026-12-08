package com.legoshop.repository.jdbc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;

/** Loads application-owned SQL resources once when a repository is initialized. */
public class SqlLoader {
    public String load(String path) {
        if (path == null || !path.matches("[a-z0-9/-]+\\.sql") || path.contains("..")) {
            throw new IllegalArgumentException("Invalid SQL resource path: " + path);
        }
        var resource = new ClassPathResource("sql/" + path);
        try (var input = resource.getInputStream()) {
            String sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            if (sql.isBlank()) {
                throw new IllegalStateException("Empty SQL resource: " + path);
            }
            return sql;
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot load SQL resource: " + path, ex);
        }
    }
}
