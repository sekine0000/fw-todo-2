package com.example.todoapp;

import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TaskShareService {
    private final TaskShareMapper shares;
    private final TodoMapper todos;
    public TaskShareService(TaskShareMapper shares, TodoMapper todos) {
        this.shares = shares;
        this.todos = todos;
    }
    private LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
    public Todo task(Long id) {
        Todo todo = todos.findById(id);
        if (todo == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return todo;
    }
    public TaskShareMapper.Share create(Long id, String duration, String owner) {
        long hours = switch (duration) {
            case "1h" -> 1;
            case "24h" -> 24;
            case "7d" -> 168;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        };
        task(id);
        var share = new TaskShareMapper.Share(UUID.randomUUID().toString(), id, owner, now().plusHours(hours));
        shares.insert(share);
        return share;
    }
    public String createPermalink(Long id) {
        task(id);
        shares.createPermalink(id, UUID.randomUUID().toString());
        String token = shares.permalink(id);
        if (token == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return token;
    }
    public String permalink(Long id) { return shares.permalink(id); }
    public List<TaskShareMapper.Share> list(Long id) { return shares.list(id, now()); }
    public void revoke(Long id, String token) {
        if (shares.revokePermalink(id, token) == 0 && shares.revoke(id, token) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    public Todo view(String token) {
        if (!token.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        Todo todo = shares.viewPermalink(token);
        if (todo == null) todo = shares.view(token, now());
        if (todo == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return todo;
    }
    @Scheduled(fixedDelayString = "${todo.share.cleanup-delay-ms:3600000}")
    public void cleanupExpired() { shares.cleanup(now()); }
}
