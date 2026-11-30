package com.example.todoapp;

import lombok.Data;

@Data
public class Webhook {
    private Long id;
    private String url;
    private String eventType;
    private String secret;
}
