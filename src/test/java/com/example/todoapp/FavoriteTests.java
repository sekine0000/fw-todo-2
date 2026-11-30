package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.*;

class FavoriteTests {
    @Test void persistsFavoritesFiltersBeforePaginationAndRejectsUnavailableTasks() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:favorite;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE todos (id BIGINT PRIMARY KEY, title VARCHAR(255), category VARCHAR(255), parent_id BIGINT, deleted_at TIMESTAMP, archived BOOLEAN DEFAULT FALSE, completed BOOLEAN DEFAULT FALSE, display_order INT DEFAULT 0, pinned BOOLEAN DEFAULT FALSE, due_date DATE)");
        var initializer = new FavoriteSchemaInitializer(ds);
        initializer.afterPropertiesSet();
        initializer.afterPropertiesSet();
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(ds);
        factory.setMapperLocations(new ClassPathResource("mapper/TodoMapper.xml"), new ClassPathResource("mapper/FavoriteMapper.xml"));
        var session = new SqlSessionTemplate(factory.getObject());
        var mapper = session.getMapper(FavoriteMapper.class);
        var service = new FavoriteService(mapper);
        for (long id = 1; id <= 12; id++) {
            jdbc.update("INSERT INTO todos (id, title, category) VALUES (?, ?, 'work')", id, "Task " + id);
            assertThat(service.toggle(id)).isTrue();
        }
        assertThat(mapper.count("", "work", false)).isEqualTo(12);
        assertThat(mapper.searchPage("", "work", false, "manual", 10)).extracting(Todo::getId).containsExactly(11L, 12L);
        assertThat(service.toggle(1L)).isFalse();
        assertThat(mapper.ids()).doesNotContain(1L);
        assertThat(service.toggle(1L)).isTrue();
        assertThatThrownBy(() -> mapper.insert(1L)).isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
        jdbc.update("UPDATE todos SET archived = TRUE WHERE id = 2");
        assertThatThrownBy(() -> service.toggle(2L)).hasMessageContaining("404");
        assertThatThrownBy(() -> service.toggle(99L)).hasMessageContaining("404");
        assertThat(mapper.count("", "work", false)).isEqualTo(11);
        jdbc.update("DELETE FROM todos WHERE id = 1");
        assertThat(mapper.ids()).doesNotContain(1L);
    }
}
