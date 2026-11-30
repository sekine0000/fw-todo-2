package com.example.todoapp;

import java.time.LocalDateTime;

public record WebhookLog(Long id, Long webhookId, String eventType, String eventId,
        Integer statusCode, boolean success, String message, LocalDateTime createdAt) {}
