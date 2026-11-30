package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

/** Adds the nullable Markdown column to existing installations, preserving existing notes. */
@Component
@DependsOnDatabaseInitialization
public class MemoSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;

    public MemoSchemaInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            boolean hasMemo = false;
            try (var rows = statement.executeQuery("SELECT * FROM todos WHERE 1 = 0")) {
                var metadata = rows.getMetaData();
                for (int i = 1; i <= metadata.getColumnCount(); i++) {
                    if ("memo".equalsIgnoreCase(metadata.getColumnName(i))) hasMemo = true;
                }
            }
            if (!hasMemo) statement.execute("ALTER TABLE todos ADD COLUMN memo TEXT NULL");
        }
    }
}
