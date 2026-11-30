package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import static org.junit.jupiter.api.Assertions.*;

class LabelColorPersistenceTests {
    @Test void upsertAndResetsApplyAcrossSessions() throws Exception {
        var dataSource = new UnpooledDataSource("org.h2.Driver", "jdbc:h2:mem:label_colors;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        new LabelColorSchemaInitializer(dataSource).afterPropertiesSet();
        var configuration = new Configuration(new Environment("test", new JdbcTransactionFactory(), dataSource));
        configuration.addMapper(LabelColorMapper.class);
        try (var session = new SqlSessionFactoryBuilder().build(configuration).openSession(true)) {
            var service = new LabelColorService(session.getMapper(LabelColorMapper.class));
            service.save("priority-high", "#112233");

            service.save("priority-high", "#445566");
            service.save("status-done", "#778899");
            assertEquals("#445566", service.colors().get("priority-high"));
            try (var otherSession = new SqlSessionFactoryBuilder().build(configuration).openSession(true)) {
                var otherService = new LabelColorService(otherSession.getMapper(LabelColorMapper.class));
                assertEquals("#445566", otherService.colors().get("priority-high"));
            }
            service.reset("priority-high");
            assertEquals(LabelColorService.DEFAULTS.get("priority-high"), service.colors().get("priority-high"));
            assertEquals("#778899", service.colors().get("status-done"));
            service.resetAll();
            assertEquals(LabelColorService.DEFAULTS, service.colors());

        }
    }
}
