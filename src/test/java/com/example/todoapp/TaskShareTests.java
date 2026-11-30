package com.example.todoapp;

import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TaskShareTests {
    @Test void mysqlForeignKeyUsesSameUnsignedTypeAsTodoId() throws Exception {
        var ds = mock(javax.sql.DataSource.class);
        var connection = mock(java.sql.Connection.class);
        var statement = mock(java.sql.Statement.class);
        var metadata = mock(java.sql.DatabaseMetaData.class);
        when(ds.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDatabaseProductName()).thenReturn("MySQL");
        new TaskShareSchemaInitializer(ds).afterPropertiesSet();
        var sql = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(statement).execute(sql.capture());
        assertThat(sql.getValue()).contains("todo_id BIGINT UNSIGNED NOT NULL");
        for (String file : new String[]{"initdb/09_create_task_shares.sql", "migrations/20261130_add_task_shares.sql"}) {
            assertThat(java.nio.file.Files.readString(java.nio.file.Path.of(file)))
                    .contains("todo_id BIGINT UNSIGNED NOT NULL");
        }
    }

    @Test void persistsExpiresRevokesAndCleansShares() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:shares;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE todos(id BIGINT PRIMARY KEY, title VARCHAR(255), deleted_at TIMESTAMP, archived BOOLEAN DEFAULT FALSE)");
        var permalinkSchema = new PermalinkSchemaInitializer(ds);
        permalinkSchema.afterPropertiesSet();
        permalinkSchema.afterPropertiesSet();
        var initializer = new TaskShareSchemaInitializer(ds);
        initializer.afterPropertiesSet();
        initializer.afterPropertiesSet();
        jdbc.update("INSERT INTO todos(id,title) VALUES(1,'Task')");
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(ds);
        var config = new org.apache.ibatis.session.Configuration();
        config.setMapUnderscoreToCamelCase(true);
        config.addMapper(TaskShareMapper.class);
        factory.setConfiguration(config);
        var mapper = new SqlSessionTemplate(factory.getObject()).getMapper(TaskShareMapper.class);
        var todos = mock(TodoMapper.class);
        var todo = new Todo();
        todo.setId(1L);
        when(todos.findById(1L)).thenReturn(todo);
        var service = new TaskShareService(mapper, todos);
        String permalink = service.createPermalink(1L);
        assertThat(UUID.fromString(permalink).version()).isEqualTo(4);
        assertThat(service.createPermalink(1L)).isEqualTo(permalink);
        assertThat(service.view(permalink).getTitle()).isEqualTo("Task");
        jdbc.update("UPDATE todos SET archived=TRUE WHERE id=1");
        assertThatThrownBy(() -> service.view(permalink)).hasMessageContaining("404");
        jdbc.update("UPDATE todos SET archived=FALSE WHERE id=1");
        service.revoke(1L, permalink);
        assertThatThrownBy(() -> service.view(permalink)).hasMessageContaining("404");
        for (String duration : new String[]{"1h", "24h", "7d"}) {
            var share = service.create(1L, duration, "alice");
            assertThat(UUID.fromString(share.token()).version()).isEqualTo(4);
            assertThat(service.view(share.token()).getTitle()).isEqualTo("Task");
        }
        assertThat(service.list(1L)).hasSize(3);

        var token = service.list(1L).getFirst().token();

        service.revoke(1L, token);
        assertThatThrownBy(() -> service.view(token)).hasMessageContaining("404");
        final String expiredToken = service.list(1L).getFirst().token();
        jdbc.update("UPDATE task_shares SET expires_at=? WHERE token=?", LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1), expiredToken);
        assertThatThrownBy(() -> service.view(expiredToken)).hasMessageContaining("404");
        service.cleanupExpired();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_shares", Integer.class)).isEqualTo(1);
        String remaining = service.list(1L).getFirst().token();
        jdbc.update("UPDATE todos SET deleted_at=CURRENT_TIMESTAMP WHERE id=1");
        assertThatThrownBy(() -> service.view(remaining)).hasMessageContaining("404");
        jdbc.update("UPDATE todos SET deleted_at=NULL,archived=TRUE WHERE id=1");
        assertThatThrownBy(() -> service.view(remaining)).hasMessageContaining("404");
        assertThatThrownBy(() -> service.create(1L, "forever", "alice")).hasMessageContaining("400");
        assertThatThrownBy(() -> service.create(99L, "1h", "alice")).hasMessageContaining("404");
    }
}
