package com.example.todoapp;

import javax.sql.DataSource;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class WebhookSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;
    public WebhookSchemaInitializer(DataSource dataSource) { this.dataSource = dataSource; }
    public void afterPropertiesSet() {
        new ResourceDatabasePopulator(new ClassPathResource("db/webhooks.sql")).execute(dataSource);
    }
}
