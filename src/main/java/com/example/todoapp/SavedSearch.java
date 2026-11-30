package com.example.todoapp;

import lombok.Data;

@Data
public class SavedSearch {
    private Long id;
    private String name;
    private String conditions;
    private long useCount;
}
