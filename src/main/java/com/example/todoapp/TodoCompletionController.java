package com.example.todoapp;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class TodoCompletionController {
    private final TodoService todos;

    public TodoCompletionController(TodoService todos) {
        this.todos = todos;
    }

    public record CompletionRequest(@jakarta.validation.constraints.NotNull Boolean completed) {}

    @PostMapping("/todos/{id}/completion")
    public ResponseEntity<?> complete(@PathVariable Long id, @jakarta.validation.Valid @RequestBody CompletionRequest request) {
        todos.updateStatusByIds(List.of(id), request.completed());
        Todo todo = todos.findById(id);
        if (todo == null) return ResponseEntity.notFound().build();
        if (Boolean.TRUE.equals(todo.getCompleted()) != request.completed()) {
            return ResponseEntity.status(409).body(Map.of("message",
                    "サブタスクがあるタスクの状態は、サブタスクの完了状況に従います。"));
        }
        return ResponseEntity.ok(com.example.todoapp.api.TodoDto.from(todo));
    }
}
