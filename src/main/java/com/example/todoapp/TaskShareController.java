package com.example.todoapp;

import java.security.Principal;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class TaskShareController {
    private final TaskShareService service;
    private final MarkdownMemo markdown;
    public TaskShareController(TaskShareService service, MarkdownMemo markdown) {
        this.service = service;
        this.markdown = markdown;
    }
    @GetMapping("/share/{token}")
    public String view(@PathVariable String token, Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        Todo todo = service.view(token);
        model.addAttribute("todo", todo);
        model.addAttribute("memoHtml", markdown.render(todo.getMemo()));
        return "shared-task";
    }
    @GetMapping("/todos/{id}/shares")
    public String manage(@PathVariable Long id, Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("todo", service.task(id));
        model.addAttribute("shares", service.list(id));
        return "task-shares";
    }
    @PostMapping("/todos/{id}/shares")
    public String create(@PathVariable Long id, @RequestParam String duration, Principal principal) {
        service.create(id, duration, principal == null ? "anonymous" : principal.getName());
        return "redirect:/todos/" + id + "/shares";
    }
    @PostMapping("/todos/{id}/shares/{token}/revoke")
    public String revoke(@PathVariable Long id, @PathVariable String token) {
        service.revoke(id, token);
        return "redirect:/todos/" + id + "/shares";
    }
}
