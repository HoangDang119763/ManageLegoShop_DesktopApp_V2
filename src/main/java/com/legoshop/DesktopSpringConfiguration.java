package com.legoshop;

import com.legoshop.service.CategoryService;
import com.legoshop.service.SupplierService;
import com.legoshop.repository.jdbc.LegacyConnectionBridge;
import com.legoshop.repository.jdbc.DataSourceConnectionFactory;
import com.legoshop.repository.jdbc.ConnectionFactory;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DesktopSpringConfiguration {
    @org.springframework.beans.factory.annotation.Autowired
    void configureImportBatch(
            @org.springframework.beans.factory.annotation.Value("${app.excel.import-batch-size:250}") int batchSize) {
        com.legoshop.repository.jdbc.JdbcBatch.configureImportSize(batchSize);
    }

    @Bean
    ConnectionFactory connectionFactory(DataSource dataSource, DataSourceProperties properties) {
        if (missing(properties.getUrl()) || missing(properties.getUsername())
                || missing(properties.getPassword())) {
            throw new IllegalStateException(
                    "Database settings are missing: configure DB_URL, DB_USERNAME and DB_PASSWORD");
        }
        return new DataSourceConnectionFactory(dataSource);
    }

    private static boolean missing(String value) {
        return value == null || value.isBlank() || value.contains("${");
    }

    @Bean
    LegacyConnectionBridge legacyConnections(ConnectionFactory connectionFactory,
            NamedParameterJdbcTemplate namedJdbc) {
        LegacyConnectionBridge.configure(connectionFactory);
        LegacyConnectionBridge.configureJdbc(namedJdbc);
        return LegacyConnectionBridge.getInstance();
    }

    /**
     * Compatibility bridge for the pilot. Existing callers still use
     * CategoryService.getInstance(), so Spring exposes that exact instance instead
     * of creating a second business-service object.
     */
    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_SINGLETON)
    CategoryService categoryService(LegacyConnectionBridge legacyConnections) {
        return CategoryService.getInstance();
    }

    @Bean
    SupplierService supplierService(LegacyConnectionBridge legacyConnections) {
        return SupplierService.getInstance();
    }
}
