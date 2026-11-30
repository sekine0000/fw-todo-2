package com.example.todoapp;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FavoriteService {
    private final FavoriteMapper mapper;
    public FavoriteService(FavoriteMapper mapper) { this.mapper = mapper; }

    @Transactional
    public boolean toggle(Long todoId) {
        // Lock the task to serialize toggles even when no favorite row exists yet.
        if (mapper.lockTask(todoId) == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "タスクが見つかりません");
        if (mapper.delete(todoId) > 0) return false;
        mapper.insert(todoId);
        return true;
    }
}
