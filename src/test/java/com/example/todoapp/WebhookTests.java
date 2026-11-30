package com.example.todoapp;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class WebhookTests {
    @org.springframework.context.annotation.Configuration
    @org.springframework.scheduling.annotation.EnableAsync
    static class AsyncConfig {}

    @Test void applicationEventRunsOnWebhookExecutor() throws Exception {
        var mapper = mock(WebhookMapper.class);
        var done = new java.util.concurrent.CountDownLatch(1);
        var thread = new java.util.concurrent.atomic.AtomicReference<String>();
        when(mapper.list()).thenAnswer(call -> {
            thread.set(Thread.currentThread().getName()); done.countDown(); return List.of();
        });
        try (var context = new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
            context.register(AsyncConfig.class, WebhookConfiguration.class, WebhookSender.class);
            context.registerBean(WebhookMapper.class, () -> mapper);
            context.refresh();
            context.publishEvent(TaskWebhookEvent.of("task.created", new Todo(), null));
            assertThat(done.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            assertThat(thread.get()).startsWith("webhook-");
        }
    }

    Webhook hook(long id, String type) {
        var hook = new Webhook(); hook.setId(id); hook.setEventType(type);
        hook.setUrl("https://example.com/hook"); hook.setSecret("key"); return hook;
    }

    @Test void signatureMatchesKnownVector() throws Exception {
        assertThat(WebhookSender.signature("key", "The quick brown fox jumps over the lazy dog".getBytes(StandardCharsets.UTF_8)))
            .isEqualTo("sha256=f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8");
    }

    @Test void signsExactBodyFiltersSubscriptionsAndRecordsHttpFailure() {
        var mapper = mock(WebhookMapper.class);
        when(mapper.list()).thenReturn(List.of(hook(1, "task.created"), hook(2, "task.deleted"), hook(3, "*")));
        var client = new RestTemplate();
        var server = MockRestServiceServer.bindTo(client).build();
        var todo = new Todo(); todo.setId(10L); todo.setTitle("日本語タスク");
        var event = TaskWebhookEvent.of("task.created", todo, null);
        server.expect(requestTo("https://example.com/hook")).andExpect(method(HttpMethod.POST))
            .andExpect(header("X-Webhook-Event", "task.created"))
            .andExpect(request -> {
                var bytes = ((org.springframework.mock.http.client.MockClientHttpRequest) request).getBodyAsBytes();
                try { assertThat(request.getHeaders().getFirst("X-Webhook-Signature"))
                    .isEqualTo(WebhookSender.signature("key", bytes)); }
                catch (Exception ex) { throw new AssertionError(ex); }
                assertThat(new String(bytes, StandardCharsets.UTF_8)).contains("日本語タスク").doesNotContain("targetId", "secret");
            }).andRespond(withSuccess());
        server.expect(requestTo("https://example.com/hook")).andRespond(withServerError());
        new WebhookSender(mapper, client).onEvent(event);
        server.verify();
        verify(mapper).log(1L, event.event(), event.id(), 200, true, "Delivered");
        verify(mapper).log(3L, event.event(), event.id(), 500, false, "HTTP 500");
    }

    @Test void testOnlyTargetsSelectedHookAndLogsConnectionFailure() {
        var mapper = mock(WebhookMapper.class);
        when(mapper.list()).thenReturn(List.of(hook(1,"*"), hook(2,"task.deleted")));
        var client = new RestTemplate(); var server = MockRestServiceServer.bindTo(client).build();
        server.expect(requestTo("https://example.com/hook"))
            .andRespond(withException(new java.io.IOException("private data")));
        var event = TaskWebhookEvent.of("webhook.test", null, 2L);
        new WebhookSender(mapper, client).onEvent(event);
        server.verify();
        verify(mapper).log(eq(2L), eq("webhook.test"), eq(event.id()), isNull(), eq(false),
            eq("Delivery failed: ResourceAccessException"));
    }

    @Test void publishesAfterCommitAndDropsRolledBackEventsWithImmutableSnapshot() {
        var publisher = mock(ApplicationEventPublisher.class);
        var service = new WebhookEventPublisher(publisher);
        var todo = new Todo(); todo.setId(1L); todo.setTitle("before");
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.publish("task.created", todo); todo.setTitle("after");
            verifyNoInteractions(publisher);
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());
            var captured = org.mockito.ArgumentCaptor.forClass(Object.class);
            verify(publisher).publishEvent(captured.capture());
            assertThat(((TaskWebhookEvent) captured.getValue()).task().title()).isEqualTo("before");
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
        reset(publisher);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.publish("task.deleted", todo);
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(1));
            verifyNoInteractions(publisher);
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }

    @Test void schemaAndMyBatisPersistLogsAfterDeletion() throws Exception {
        var ds = new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:h2:mem:webhooks;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        var initializer = new WebhookSchemaInitializer(ds); initializer.afterPropertiesSet(); initializer.afterPropertiesSet();
        var factory = new org.mybatis.spring.SqlSessionFactoryBean(); factory.setDataSource(ds);
        var config = new org.apache.ibatis.session.Configuration(); config.setMapUnderscoreToCamelCase(true);
        config.addMapper(WebhookMapper.class); factory.setConfiguration(config);
        var mapper = new org.mybatis.spring.SqlSessionTemplate(factory.getObject()).getMapper(WebhookMapper.class);
        var hook = hook(1, "*"); mapper.insert(hook);
        assertThat(mapper.find(hook.getId()).getSecret()).isEqualTo("key");
        mapper.log(hook.getId(), "webhook.test", "id", 200, true, "Delivered");
        mapper.delete(hook.getId());
        assertThat(mapper.list()).isEmpty();
        assertThat(mapper.logs()).singleElement().satisfies(log -> {
            assertThat(log.success()).isTrue(); assertThat(log.createdAt()).isNotNull();
        });
    }
}
