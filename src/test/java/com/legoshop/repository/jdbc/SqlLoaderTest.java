package com.legoshop.repository.jdbc;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SqlLoaderTest {
    private final SqlLoader loader = new SqlLoader();

    @Test
    void loadsPackagedSqlAndRejectsMissingOrEmptyResources() {
        String sql = loader.load("statistics/quarterly-employee-revenue.sql");
        assertTrue(sql.contains(":year"));
        assertThrows(IllegalStateException.class, () -> loader.load("statistics/missing.sql"));
        assertThrows(IllegalArgumentException.class, () -> loader.load("../application.yml"));
    }
}
