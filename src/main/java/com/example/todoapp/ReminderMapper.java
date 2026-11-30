package com.example.todoapp;

import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReminderMapper {
    record Reminder(Long id, String title, LocalDate dueDate) {}

    @Select("""
            SELECT id, title, due_date AS dueDate FROM todos
            WHERE completed = FALSE AND archived = FALSE AND deleted_at IS NULL
              AND due_date >= #{from} AND due_date <= #{to}
              AND parent_id IS NULL
            ORDER BY due_date, id
            """)
    List<Reminder> findDueSoon(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
