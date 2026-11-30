package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class TaskShareSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;
    public TaskShareSchemaInitializer(DataSource dataSource) { this.dataSource = dataSource; }
    @Override
    public void afterPropertiesSet() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            boolean mysql = "MySQL".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName());
            String idType = mysql ? "BIGINT UNSIGNED" : "BIGINT";
            statement.execute("CREATE TABLE IF NOT EXISTS task_shares (token VARCHAR(36) PRIMARY KEY, todo_id "
                    + idType + " NOT NULL, created_by VARCHAR(255) NOT NULL, expires_at TIMESTAMP NOT NULL, FOREIGN KEY (todo_id) REFERENCES todos(id) ON DELETE CASCADE)");
        }
    }
}
