package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class PermalinkSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;
    public PermalinkSchemaInitializer(DataSource dataSource) { this.dataSource = dataSource; }
    @Override
    public void afterPropertiesSet() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            boolean found = false;
            try (var columns = connection.getMetaData().getColumns(connection.getCatalog(), null, "%", "%")) {
                while (columns.next()) {
                    if ("todos".equalsIgnoreCase(columns.getString("TABLE_NAME"))
                            && "share_token".equalsIgnoreCase(columns.getString("COLUMN_NAME"))) found = true;
                }
            }
            if (!found) statement.execute("ALTER TABLE todos ADD COLUMN share_token VARCHAR(36) NULL UNIQUE");
        }
    }
}
