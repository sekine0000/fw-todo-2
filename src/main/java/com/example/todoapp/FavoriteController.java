package com.example.todoapp;

import org.springframework.web.bind.annotation.*;

@RestController
public class FavoriteController {
    private final FavoriteService service;
    public FavoriteController(FavoriteService service) { this.service = service; }
    public record FavoriteState(Long todoId, boolean favorite) {}

    @PostMapping({"/api/todos/{id}/favorite", "/ui-api/todos/{id}/favorite"})
    public FavoriteState toggle(@PathVariable Long id) {
        return new FavoriteState(id, service.toggle(id));
    }
}
