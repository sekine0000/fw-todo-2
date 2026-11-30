package com.example.todoapp;

import java.time.Instant;
import java.util.UUID;

public record TaskWebhookEvent(String id, String event, String occurredAt, TaskData task, Long targetId) {
    public record TaskData(Long id, String title, String category, Integer priority,
            Boolean completed, String dueDate, Long parentId) {}
    public static TaskWebhookEvent of(String type, Todo todo, Long target) {
        return new TaskWebhookEvent(UUID.randomUUID().toString(), type, Instant.now().toString(),
            todo == null ? null : new TaskData(todo.getId(), todo.getTitle(), todo.getCategory(),
                todo.getPriority(), todo.getCompleted(), todo.getDueDate() == null ? null : todo.getDueDate().toString(),
                todo.getParentId()), target);
    }
}
