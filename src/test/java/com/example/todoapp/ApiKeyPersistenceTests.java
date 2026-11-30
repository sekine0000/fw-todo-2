package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import static org.junit.jupiter.api.Assertions.*;

class ApiKeyPersistenceTests {
    @Test void schemaIsIdempotentAndIssuanceLookupListingAndRevocationWork() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:keys;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        var schema = new ResourceDatabasePopulator(new ClassPathResource("db/08_create_api_keys.sql"));
        schema.execute(ds);
        schema.execute(ds);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(ds);
        var sf = factory.getObject();
        sf.getConfiguration().setMapUnderscoreToCamelCase(true);
        sf.getConfiguration().addMapper(ApiKeyMapper.class);
        var mapper = new SqlSessionTemplate(sf).getMapper(ApiKeyMapper.class);
        var service = new ApiKeyService(mapper);
        String raw = service.issue("automation", "admin");
        var jdbc = new JdbcTemplate(ds);
        assertEquals(ApiKeyService.hash(raw), jdbc.queryForObject("SELECT key_hash FROM api_keys", String.class));
        var info = service.authenticate(raw);
        assertNotNull(info);
        assertEquals("automation", info.name());
        assertEquals("admin", info.owner());
        assertNotNull(info.createdAt());
        assertEquals(info, mapper.findAll().getFirst());
        assertEquals(1, mapper.delete(info.id()));
        assertNull(service.authenticate(raw));
        assertTrue(mapper.findAll().isEmpty());
        assertEquals(0, mapper.delete(info.id()));
    }
}
