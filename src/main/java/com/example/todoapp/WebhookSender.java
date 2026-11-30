package com.example.todoapp;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.event.EventListener;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import tools.jackson.databind.json.JsonMapper;

@Component
public class WebhookSender {
    private final WebhookMapper mapper;
    private final RestTemplate client;
    private final JsonMapper json = JsonMapper.builder().build();
    public WebhookSender(WebhookMapper mapper, @Qualifier("webhookRestTemplate") RestTemplate client) {
        this.mapper = mapper; this.client = client;
    }
    public static String signature(String secret, byte[] body) throws java.security.GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
    }
    @Async("webhookExecutor")
    @EventListener
    public void onEvent(TaskWebhookEvent event) {
        for (Webhook hook : mapper.list()) {
            if (event.targetId() != null ? !event.targetId().equals(hook.getId())
                    : !("*".equals(hook.getEventType()) || event.event().equals(hook.getEventType()))) continue;
            deliver(hook, event);
        }
    }
    private void deliver(Webhook hook, TaskWebhookEvent event) {
        Integer status = null;
        boolean success = false;
        String message;
        try {
            // Sign exactly the UTF-8 bytes sent on the wire.
            byte[] body = json.writeValueAsBytes(new Payload(event.id(), event.event(), event.occurredAt(), event.task()));
            var headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Webhook-Signature", signature(hook.getSecret(), body));
            headers.set("X-Webhook-Id", event.id());
            headers.set("X-Webhook-Event", event.event());
            status = client.exchange(hook.getUrl(), HttpMethod.POST, new HttpEntity<>(body, headers), Void.class).getStatusCode().value();
            success = status >= 200 && status < 300;
            message = success ? "Delivered" : "HTTP " + status;
        } catch (RestClientResponseException ex) {
            status = ex.getStatusCode().value(); message = "HTTP " + status;
        } catch (Exception ex) {
            message = "Delivery failed: " + ex.getClass().getSimpleName();
        }
        mapper.log(hook.getId(), event.event(), event.id(), status, success, message);
    }
    public record Payload(String id, String event, String occurredAt, TaskWebhookEvent.TaskData task) {}
}
