package com.legoshop;

import com.legoshop.service.CategoryService;
import com.legoshop.repository.jdbc.LegacyConnectionBridge;
import com.legoshop.repository.jdbc.ConnectionFactory;
import com.legoshop.controller.CategoryController;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/lego_shop",
        "spring.datasource.username=test",
        "spring.datasource.password=test",
        "spring.datasource.hikari.minimum-idle=0",
        "spring.flyway.enabled=false"
})
class SpringIntegrationTest {
    @Autowired
    private org.springframework.context.ApplicationContext context;

    @Test
    void springOwnsOneHikariPoolAndLegacyAccessUsesItsFactory() {
        DataSource dataSource = context.getBean(DataSource.class);
        assertSame(dataSource, context.getBean(DataSource.class));
        assertSame(HikariDataSource.class, dataSource.getClass());
        assertEquals(1, context.getBeanNamesForType(DataSource.class).length);
        assertEquals(3, ((HikariDataSource) dataSource).getMaximumPoolSize());
        assertSame(context.getBean(ConnectionFactory.class),
                LegacyConnectionBridge.getInstance().getConnectionFactory());
    }

    @Test
    void startsOneNonWebContextAndKeepsServiceSingleton() {
        assertSame(context.getBean(CategoryService.class), context.getBean(CategoryService.class));
    }

    @Test
    void createsIndependentPrototypeControllersWithConstructorInjection() {
        CategoryController first = context.getBean(CategoryController.class);
        CategoryController second = context.getBean(CategoryController.class);

        assertNotSame(first, second);
        // The controller exposes no mutable service setter. Successful creation
        // proves constructor injection resolved CategoryService.
    }
}
