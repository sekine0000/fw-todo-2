package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class FavoriteSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;
    public FavoriteSchemaInitializer(DataSource dataSource) { this.dataSource = dataSource; }
    @Override public void afterPropertiesSet() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            boolean mysql = "MySQL".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName());
            String idType = mysql ? "BIGINT UNSIGNED" : "BIGINT";
            statement.execute("CREATE TABLE IF NOT EXISTS favorite (todo_id " + idType + " NOT NULL PRIMARY KEY,"
                    + " CONSTRAINT fk_favorite_todo FOREIGN KEY (todo_id) REFERENCES todos(id) ON DELETE CASCADE)");
        }
    }
}
