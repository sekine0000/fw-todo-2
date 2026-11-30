package com.example.todoapp;

import java.time.LocalDate;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class ReminderController {
    private final ReminderMapper mapper;

    public ReminderController(ReminderMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping("/settings/notifications")
    public String settings() {
        return "notification-settings";
    }

    @GetMapping({"/api/todos/reminders", "/ui-api/todos/reminders"})
    public ResponseEntity<List<ReminderMapper.Reminder>> reminders(
            @RequestParam(defaultValue = "1") int days) {
        if (days < 0 || days > 30) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "days must be between 0 and 30");
        }
        LocalDate today = LocalDate.now();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(mapper.findDueSoon(today, today.plusDays(days)));
    }
}
