package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class SavedSearchSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;
    public SavedSearchSchemaInitializer(DataSource dataSource) { this.dataSource = dataSource; }

    @Override public void afterPropertiesSet() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            boolean mysql = "MySQL".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName());
            // H2 stores JSON text in VARCHAR to avoid its JSON string-literal wrapping behavior.
            statement.execute("CREATE TABLE IF NOT EXISTS saved_searches ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100) NOT NULL, "
                    + "conditions " + (mysql ? "JSON" : "VARCHAR(10000)") + " NOT NULL, "
                    + "use_count BIGINT NOT NULL DEFAULT 0)");
        }
    }
}
