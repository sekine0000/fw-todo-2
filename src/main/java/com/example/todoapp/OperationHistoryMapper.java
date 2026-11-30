package com.example.todoapp;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface OperationHistoryMapper {
    @Insert("INSERT INTO operation_history(operation_type,before_data,after_data) VALUES(#{operationType},#{beforeData},#{afterData})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(OperationHistory history);
    @Select("SELECT * FROM operation_history ORDER BY id DESC LIMIT 100 OFFSET #{offset}")
    List<OperationHistory> list(long offset);
    @Select("SELECT * FROM operation_history WHERE id=#{id} FOR UPDATE")
    OperationHistory lock(Long id);
    @Update("UPDATE operation_history SET undone=TRUE WHERE id=#{id} AND undone=FALSE")
    int markUndone(Long id);
    @Select("SELECT * FROM todos WHERE id=#{id} FOR UPDATE")
    Todo lockTask(Long id);
    @Select("SELECT id FROM todos WHERE parent_id=#{id} AND deleted_at IS NULL AND archived=FALSE ORDER BY id FOR UPDATE")
    List<Long> lockActiveChildIds(Long id);
    @Update("""
        UPDATE todos SET title=#{title}, detail=#{detail}, memo=#{memo}, category=#{category},
        priority=#{priority}, due_date=#{dueDate}, completed=#{completed}, completed_at=#{completedAt},
        pinned=#{pinned}, in_progress=#{inProgress}, deleted_at=#{deletedAt}, archived=#{archived}, archived_at=#{archivedAt},
        display_order=#{displayOrder}, updated_at=CURRENT_TIMESTAMP WHERE id=#{id}
        """)
    int restore(Todo todo);
}
