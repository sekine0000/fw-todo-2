package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

/** Expands the legacy description column without changing existing values. */
@Component
@DependsOnDatabaseInitialization
public class RichTextSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;

    public RichTextSchemaInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            boolean expand = false;
            try (var rows = statement.executeQuery("SELECT detail FROM todos WHERE 1 = 0")) {
                expand = rows.getMetaData().getPrecision(1) < 64000;
            }
            if (expand) statement.execute("ALTER TABLE todos MODIFY COLUMN detail TEXT NULL");
        }
    }
}
