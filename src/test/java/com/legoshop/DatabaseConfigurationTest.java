package com.legoshop;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DatabaseConfigurationTest {
    @Test
    void missingSettingsFailBeforeLegacyFactoryIsExposed() {
        var properties = new DataSourceProperties();
        properties.setUrl("jdbc:postgresql://localhost:5432/test");
        properties.setUsername("tester");

        var error = assertThrows(IllegalStateException.class,
                () -> new DesktopSpringConfiguration().connectionFactory(mock(DataSource.class), properties));
        assertTrue(error.getMessage().contains("DB_PASSWORD"));
    }
}
