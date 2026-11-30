package com.example.todoapp;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TaskShareMapper {
    @Update("UPDATE todos SET share_token=#{token} WHERE id=#{id} AND share_token IS NULL AND deleted_at IS NULL AND archived=FALSE")
    int createPermalink(@Param("id") Long id, @Param("token") String token);

    @Select("SELECT share_token FROM todos WHERE id=#{id} AND deleted_at IS NULL AND archived=FALSE")
    String permalink(Long id);

    @Select("SELECT * FROM todos WHERE share_token=#{token} AND deleted_at IS NULL AND archived=FALSE")
    Todo viewPermalink(String token);

    @Update("UPDATE todos SET share_token=NULL WHERE id=#{id} AND share_token=#{token}")
    int revokePermalink(@Param("id") Long id, @Param("token") String token);
    record Share(String token, Long todoId, String createdBy, LocalDateTime expiresAt) {}

    @Insert("INSERT INTO task_shares(token,todo_id,created_by,expires_at) VALUES(#{token},#{todoId},#{createdBy},#{expiresAt})")
    void insert(Share share);

    @Select("SELECT token,todo_id,created_by,expires_at FROM task_shares WHERE todo_id=#{id} AND expires_at > #{now} ORDER BY expires_at")
    List<Share> list(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Select("SELECT t.* FROM todos t JOIN task_shares s ON s.todo_id=t.id WHERE s.token=#{token} AND s.expires_at > #{now} AND t.deleted_at IS NULL AND t.archived=FALSE")
    Todo view(@Param("token") String token, @Param("now") LocalDateTime now);

    @Delete("DELETE FROM task_shares WHERE token=#{token} AND todo_id=#{id}")
    int revoke(@Param("id") Long id, @Param("token") String token);

    @Delete("DELETE FROM task_shares WHERE expires_at <= #{now}")
    int cleanup(LocalDateTime now);
}
