package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class SavedSearchTests {
    @Test void persistsJsonAndOrdersByExecutionCount() throws Exception {
        var ds = new UnpooledDataSource("org.h2.Driver",
                "jdbc:h2:mem:saved_searches;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        new SavedSearchSchemaInitializer(ds).afterPropertiesSet();
        new SavedSearchSchemaInitializer(ds).afterPropertiesSet();
        var config = new Configuration(new Environment("test", new JdbcTransactionFactory(), ds));
        config.addMapper(SavedSearchMapper.class);
        var factory = new SqlSessionFactoryBuilder().build(config);
        var conditions = new SearchConditions("開発 & \"確認\"", "プログラミング", "desc", true, true, false);
        Long secondId;
        try (var session = factory.openSession(true)) {
            var service = new SavedSearchService(session.getMapper(SavedSearchMapper.class), JsonMapper.builder().build());
            var first = service.save("最初", conditions);
            var second = service.save(" よく使う ", conditions);
            secondId = second.getId();
            assertEquals(0, service.list().getFirst().getUseCount());
            assertEquals(first.getId(), service.list().getFirst().getId());
            assertEquals(conditions, service.execute(secondId));
            assertEquals(conditions, service.execute(secondId));
            assertEquals(secondId, service.list().getFirst().getId());
            assertEquals(2, service.list().getFirst().getUseCount());
            assertEquals("よく使う", service.list().getFirst().getName());
            assertThrows(ResponseStatusException.class, () -> service.execute(Long.MAX_VALUE));
            assertThrows(ResponseStatusException.class, () -> service.save("  ", conditions));
        }
        try (var session = factory.openSession(true)) {
            var mapper = session.getMapper(SavedSearchMapper.class);
            assertEquals(conditions, JsonMapper.builder().build().readValue(mapper.find(secondId).getConditions(), SearchConditions.class));
            assertEquals(2, mapper.find(secondId).getUseCount());
        }
    }
}
