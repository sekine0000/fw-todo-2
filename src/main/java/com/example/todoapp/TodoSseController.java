package com.example.todoapp;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.annotation.PreDestroy;

/** Live notifications share the same public access scope as the task list. */
@RestController
public class TodoSseController {
    private final ConcurrentHashMap<String, SseEmitter> connections = new ConcurrentHashMap<>();

    @GetMapping(value = {"/api/todos/events", "/todos/events"}, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connect() {
        String id = UUID.randomUUID().toString();
        SseEmitter emitter = new SseEmitter(300_000L);
        connections.put(id, emitter);
        emitter.onCompletion(() -> connections.remove(id, emitter));
        emitter.onTimeout(() -> {
            connections.remove(id, emitter);
            emitter.complete();
        });
        emitter.onError(error -> connections.remove(id, emitter));
        send(id, emitter, SseEmitter.event().name("connected").data("ready").reconnectTime(3000));
        return emitter;
    }

    // WebhookEventPublisher dispatches these immutable snapshots only after commit.
    @EventListener
    public void taskChanged(TaskWebhookEvent event) {
        if (event.targetId() != null || event.task() == null || !event.event().startsWith("task.")) return;
        connections.forEach((id, emitter) -> send(id, emitter,
                SseEmitter.event().id(event.id()).name(event.event()).data(event)));
    }

    @Scheduled(fixedDelay = 25_000)
    public void heartbeat() {
        connections.forEach((id, emitter) -> send(id, emitter, SseEmitter.event().comment("heartbeat")));
    }

    private void send(String id, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | RuntimeException failure) {
            connections.remove(id, emitter);
            emitter.completeWithError(failure);
        }
    }

    @PreDestroy
    public void close() {
        connections.values().forEach(SseEmitter::complete);
        connections.clear();
    }
}
