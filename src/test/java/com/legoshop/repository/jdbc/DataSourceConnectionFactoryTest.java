package com.legoshop.repository.jdbc;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataSourceConnectionFactoryTest {
    @Test
    void delegatesAcquisitionAndReturnToTheSuppliedDataSource() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);

        var factory = new DataSourceConnectionFactory(dataSource);
        assertSame(connection, factory.newConnection());
        factory.closeConnection(connection);

        verify(dataSource).getConnection();
        verify(connection).close();
    }
}
