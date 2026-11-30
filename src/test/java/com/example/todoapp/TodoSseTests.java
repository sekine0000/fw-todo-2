package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TodoSseTests {
    @Test
    void broadcastsCrudToEveryConnectionAndIgnoresWebhookTests() throws Exception {
        var controller = new TodoSseController();
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        var first = mvc.perform(get("/api/todos/events")).andExpect(request().asyncStarted())
                .andExpect(content().contentTypeCompatibleWith("text/event-stream")).andReturn();
        var second = mvc.perform(get("/api/todos/events")).andReturn();
        var todo = new Todo();
        todo.setId(7L);
        todo.setTitle("リアルタイム");
        for (String type : new String[]{"task.created", "task.updated", "task.deleted"}) {
            controller.taskChanged(TaskWebhookEvent.of(type, todo, null));
        }
        controller.taskChanged(TaskWebhookEvent.of("webhook.test", null, 1L));
        controller.heartbeat();
        for (var result : new org.springframework.test.web.servlet.MvcResult[]{first, second}) {
            assertThat(result.getResponse().getContentAsString()).contains("event:connected",
                    "event:task.created", "event:task.updated", "event:task.deleted", "\"id\":7", ":heartbeat")
                    .doesNotContain("webhook.test");
        }
        controller.close();
    }

    @Test
    void failedConnectionDoesNotPreventDeliveryToOtherClients() throws Exception {
        var controller = new TodoSseController();
        var failed = org.mockito.Mockito.mock(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.class);
        var healthy = org.mockito.Mockito.mock(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.class);
        org.mockito.Mockito.doThrow(new java.io.IOException("disconnected")).when(failed)
                .send(org.mockito.ArgumentMatchers.any(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder.class));
        var field = TodoSseController.class.getDeclaredField("connections");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var connections = (java.util.Map<String, org.springframework.web.servlet.mvc.method.annotation.SseEmitter>) field.get(controller);
        connections.put("failed", failed);
        connections.put("healthy", healthy);
        controller.heartbeat();
        assertThat(connections).containsOnlyKeys("healthy");
        org.mockito.Mockito.verify(healthy).send(org.mockito.ArgumentMatchers.any(
                org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder.class));
    }
}
