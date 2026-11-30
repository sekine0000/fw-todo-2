package com.example.todoapp;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SearchConditions(
        @NotNull @Size(max = 1000) String keyword,
        @NotNull @Size(max = 100) String category,
        @NotNull @Pattern(regexp = "manual|asc|desc") String order,
        boolean showCompleted, boolean favoriteOnly, boolean trash) {}
