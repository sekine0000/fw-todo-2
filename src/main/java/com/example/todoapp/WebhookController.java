package com.example.todoapp;

import java.net.URI;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/webhooks")
public class WebhookController {
    private final WebhookMapper mapper;
    private final ApplicationEventPublisher publisher;
    public WebhookController(WebhookMapper mapper, ApplicationEventPublisher publisher) {
        this.mapper = mapper; this.publisher = publisher;
    }
    @GetMapping public String list(Model model, jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("webhooks", mapper.list()); model.addAttribute("logs", mapper.logs());
        return "webhooks";
    }
    @PostMapping public String add(@RequestParam String url, @RequestParam String eventType,
            @RequestParam String secret, RedirectAttributes flash) {
        try {
            URI uri = URI.create(url);
            if (url.length() > 2048 || uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null
                || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                || !Set.of("*", "task.created", "task.updated", "task.deleted").contains(eventType)
                || secret.isBlank() || secret.length() > 255) throw new IllegalArgumentException();
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", "HTTP(S) URL、イベント種別、1〜255文字のシークレットを確認してください。");
            return "redirect:/admin/webhooks";
        }
        var hook = new Webhook(); hook.setUrl(url); hook.setEventType(eventType); hook.setSecret(secret);
        mapper.insert(hook);
        return "redirect:/admin/webhooks";
    }
    @PostMapping("/{id}/delete") public String delete(@PathVariable Long id) {
        mapper.delete(id); return "redirect:/admin/webhooks";
    }
    @PostMapping("/{id}/test") public String test(@PathVariable Long id, RedirectAttributes flash) {
        if (mapper.find(id) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try {
            publisher.publishEvent(TaskWebhookEvent.of("webhook.test", null, id));
            flash.addFlashAttribute("message", "テスト送信を受け付けました。再読み込みでログを確認できます。");
        } catch (org.springframework.core.task.TaskRejectedException ex) {
            flash.addFlashAttribute("error", "送信キューが混雑しています。後で再試行してください。");
        }
        return "redirect:/admin/webhooks";
    }
}
