package com.example.todoapp;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class WebhookEventPublisher {
    private final ApplicationEventPublisher publisher;
    public WebhookEventPublisher(ApplicationEventPublisher publisher) { this.publisher = publisher; }
    public void publish(String type, Todo todo) {
        TaskWebhookEvent event = TaskWebhookEvent.of(type, todo, null);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { dispatch(event); }
            });
        } else dispatch(event);
    }
    private void dispatch(TaskWebhookEvent event) {
        try { publisher.publishEvent(event); }
        catch (RuntimeException ex) { log.error("Webhook event could not be queued: {}", event.id()); }
    }
}
