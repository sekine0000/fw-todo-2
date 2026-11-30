package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class LabelColorSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;
    public LabelColorSchemaInitializer(DataSource dataSource) { this.dataSource = dataSource; }
    @Override public void afterPropertiesSet() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS label_colors ("
                    + "user_id VARCHAR(191) NOT NULL, label_key VARCHAR(40) NOT NULL,"
                    + "color CHAR(7) NOT NULL, PRIMARY KEY(user_id, label_key))");
        }
    }
}
