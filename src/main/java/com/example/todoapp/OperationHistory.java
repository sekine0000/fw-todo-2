package com.example.todoapp;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class OperationHistory {
    private Long id;
    private String operationType;
    private String beforeData;
    private String afterData;
    private LocalDateTime createdAt;
    private boolean undone;
    public boolean isUndoable() {
        return !undone && createdAt != null && LocalDateTime.now().isBefore(createdAt.plusMinutes(5));
    }
}
