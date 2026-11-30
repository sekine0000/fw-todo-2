package com.example.todoapp;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface FavoriteMapper {
    @Select("SELECT id FROM todos WHERE id = #{id} AND deleted_at IS NULL AND archived = FALSE AND parent_id IS NULL FOR UPDATE")
    Long lockTask(Long id);
    @Select("SELECT todo_id FROM favorite ")
    List<Long> ids();
    @Delete("DELETE FROM favorite WHERE todo_id = #{todoId}")
    int delete(@Param("todoId") Long todoId);
    @Insert("INSERT INTO favorite (todo_id) VALUES (#{todoId})")
    void insert(@Param("todoId") Long todoId);
    long count(@Param("keyword") String keyword,
            @Param("category") String category, @Param("showCompleted") boolean showCompleted);
    List<Todo> searchPage(@Param("keyword") String keyword,
            @Param("category") String category, @Param("showCompleted") boolean showCompleted,
            @Param("order") String order, @Param("offset") long offset);
}
