package com.example.todoapp;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import org.junit.jupiter.api.*;
import org.mybatis.spring.*;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import tools.jackson.databind.json.JsonMapper;

class OperationHistoryTests {
    @Configuration
    @EnableAspectJAutoProxy
    @EnableTransactionManagement(order = Integer.MAX_VALUE - 1)
    static class Config {}
    AnnotationConfigApplicationContext context;
    JdbcTemplate jdbc;
    TodoService todos;
    OperationHistoryService history;
    OperationHistoryMapper mapper;

    @BeforeEach
    void setup() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds);
        jdbc.execute("""
            CREATE TABLE todos(id BIGINT AUTO_INCREMENT PRIMARY KEY, parent_id BIGINT,
            title VARCHAR(255), detail VARCHAR(255), memo TEXT, category VARCHAR(255), priority INT,
            due_date DATE, completed BOOLEAN DEFAULT FALSE, completed_at TIMESTAMP,
            pinned BOOLEAN DEFAULT FALSE, in_progress BOOLEAN DEFAULT FALSE, archived BOOLEAN DEFAULT FALSE, archived_at TIMESTAMP,
            deleted_at TIMESTAMP, display_order INT DEFAULT 2147483647,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)
            """);
        jdbc.execute("CREATE TABLE todo_history(id BIGINT AUTO_INCREMENT PRIMARY KEY, todo_id BIGINT, operation VARCHAR(32))");
        new OperationHistorySchemaInitializer(ds).afterPropertiesSet();
        new OperationHistorySchemaInitializer(ds).afterPropertiesSet();
        // H2 JSON binds JDBC strings as JSON string literals; MySQL parses them as documents.
        jdbc.execute("ALTER TABLE operation_history ALTER COLUMN before_data VARCHAR(1000000)");
        jdbc.execute("ALTER TABLE operation_history ALTER COLUMN after_data VARCHAR(1000000)");
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(ds);
        factory.setMapperLocations(new ClassPathResource("mapper/TodoMapper.xml"));
        var sf = factory.getObject();
        sf.getConfiguration().setMapUnderscoreToCamelCase(true);
        sf.getConfiguration().addMapper(TodoHistoryMapper.class);
        sf.getConfiguration().addMapper(OperationHistoryMapper.class);
        sf.getConfiguration().addMapper(KanbanMapper.class);
        var session = new SqlSessionTemplate(sf);
        mapper = spy(session.getMapper(OperationHistoryMapper.class));
        context = new AnnotationConfigApplicationContext();
        context.register(Config.class);
        context.registerBean(PlatformTransactionManager.class, () -> new DataSourceTransactionManager(ds));
        context.registerBean(TodoMapper.class, () -> session.getMapper(TodoMapper.class));
        context.registerBean(TodoHistoryMapper.class, () -> session.getMapper(TodoHistoryMapper.class));
        context.registerBean(OperationHistoryMapper.class, () -> mapper);
        context.registerBean(KanbanMapper.class, () -> session.getMapper(KanbanMapper.class));
        context.registerBean(tools.jackson.databind.ObjectMapper.class, () -> JsonMapper.builder().build());
        context.registerBean(TodoService.class, () -> new TodoService(context.getBean(TodoMapper.class), context.getBean(TodoHistoryMapper.class)));
        context.register(OperationHistoryService.class, KanbanService.class, com.example.todoapp.aspect.OperationHistoryAspect.class);
        context.refresh();
        todos = context.getBean(TodoService.class);
        history = context.getBean(OperationHistoryService.class);
    }
    @AfterEach void close() { if (context != null) context.close(); }
    Todo task() {
        var t = new Todo();
        t.setTitle("変更前"); t.setCategory("資格"); t.setPriority(2); t.setCompleted(false);
        t.setMemo("**Markdown**"); t.setDueDate(java.time.LocalDate.of(2026,12,1));
        todos.create(t);
        return todos.findById(t.getId());
    }
    long latest() { return history.list(0).getFirst().getId(); }
    @Test void updateAndDeleteCanBeUndoneOnlyOnce() {
        var t = task();
        t.setTitle("変更後"); todos.update(t);
        assertThat(history.list(0)).hasSize(1);
        assertThat(history.list(0).getFirst().getBeforeData()).contains("変更前", "Markdown");
        long id = latest(); history.undo(id);
        assertThat(todos.findById(t.getId()).getTitle()).isEqualTo("変更前");
        assertThatThrownBy(() -> history.undo(id)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        todos.delete(t.getId());
        assertThat(todos.findById(t.getId())).isNull();
        history.undo(latest());
        assertThat(todos.findById(t.getId()).getMemo()).isEqualTo("**Markdown**");
    }
    @Test void expirationConflictAndMissingHistoryAreRejected() {
        var t = task(); t.setTitle("first"); todos.update(t); long first = latest();
        t.setTitle("second"); todos.update(t);
        assertThatThrownBy(() -> history.undo(first)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        jdbc.update("UPDATE operation_history SET created_at=DATEADD('MINUTE',-6,CURRENT_TIMESTAMP)");
        assertThatThrownBy(() -> history.undo(latest())).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThatThrownBy(() -> history.undo(999L)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThat(todos.findById(t.getId()).getTitle()).isEqualTo("second");
    }
    @Test void historyFailureRollsBackTaskMutation() {
        var t = task();
        doThrow(new IllegalStateException("history unavailable")).when(mapper).insert(any());
        t.setTitle("failed");
        assertThatThrownBy(() -> todos.update(t)).isInstanceOf(IllegalStateException.class);
        assertThat(todos.findById(t.getId()).getTitle()).isEqualTo("変更前");
        assertThat(history.list(0)).isEmpty();
    }
    @Test void kanbanProgressAndNewChildConflictsArePreserved() {
        var t = task();
        context.getBean(KanbanService.class).move(t.getId(), "IN_PROGRESS");
        assertThat(context.getBean(KanbanMapper.class).list().getFirst().getStatus()).isEqualTo("IN_PROGRESS");
        history.undo(latest());
        assertThat(context.getBean(KanbanMapper.class).list().getFirst().getStatus()).isEqualTo("TODO");
        todos.togglePinned(t.getId()); long id = latest();
        todos.addSubtask(t.getId(), "new child");
        assertThatThrownBy(() -> history.undo(id)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
    @Test void subtaskUndoRestoresParentAggregationAndBulkDelete() {
        var parent = task(); todos.addSubtask(parent.getId(), "child");
        var child = todos.subtasks(parent.getId()).getFirst();
        todos.toggleSubtask(parent.getId(), child.getId());
        assertThat(todos.findById(parent.getId()).getCompleted()).isTrue();
        history.undo(latest());
        assertThat(todos.findById(parent.getId()).getCompleted()).isFalse();
        assertThat(todos.findById(child.getId()).getCompleted()).isFalse();
        todos.deleteSubtask(parent.getId(), child.getId()); history.undo(latest());
        assertThat(todos.subtasks(parent.getId())).hasSize(1);
        todos.deleteByIds(java.util.List.of(parent.getId(), child.getId())); history.undo(latest());
        assertThat(todos.findById(parent.getId())).isNotNull();
        assertThat(todos.findById(child.getId())).isNotNull();
    }
    @Test void timelineAndUndoEndpoint() throws Exception {
        var t = task(); todos.delete(t.getId());
        var resolver = new org.thymeleaf.templateresolver.ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/"); resolver.setSuffix(".html"); resolver.setCharacterEncoding("UTF-8");
        var engine = new org.thymeleaf.spring6.SpringTemplateEngine(); engine.setTemplateResolver(resolver);
        var views = new org.thymeleaf.spring6.view.ThymeleafViewResolver(); views.setTemplateEngine(engine);
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(new OperationHistoryController(history)).setViewResolvers(views).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/operation-history"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/undo/" + latest()))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNoContent());
    }
    @Test void newSubtaskPreventsUndoAndFailedUndoRollsBackAllRows() {
        var parent = task(); todos.addSubtask(parent.getId(), "child");
        var child = todos.subtasks(parent.getId()).getFirst();
        todos.toggleSubtask(parent.getId(), child.getId()); long id = latest();
        doAnswer(invocation -> {
            Todo original = invocation.getArgument(0);
            if (original.getParentId() != null) throw new IllegalStateException("restore failed");
            return invocation.callRealMethod();
        }).when(mapper).restore(any());
        assertThatThrownBy(() -> history.undo(id)).isInstanceOf(IllegalStateException.class);
        assertThat(todos.findById(parent.getId()).getCompleted()).isTrue();
        assertThat(todos.findById(child.getId()).getCompleted()).isTrue();
        assertThat(history.list(0).getFirst().isUndone()).isFalse();
        reset(mapper);
        history.undo(id);
        todos.toggleSubtask(parent.getId(), child.getId());
        long previous = latest();
        // The new child's incomplete state also changes the parent; both are conflicts.
        todos.addSubtask(parent.getId(), "new child");
        assertThatThrownBy(() -> history.undo(previous)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
}
