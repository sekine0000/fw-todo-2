package com.example.todoapp;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface WebhookMapper {
    @Select("SELECT id,url,event_type,secret FROM webhooks ORDER BY id DESC")
    List<Webhook> list();
    @Select("SELECT id,url,event_type,secret FROM webhooks WHERE id=#{id}")
    Webhook find(Long id);
    @Insert("INSERT INTO webhooks(url,event_type,secret) VALUES(#{url},#{eventType},#{secret})")
    @Options(useGeneratedKeys=true, keyProperty="id")
    void insert(Webhook hook);
    @Delete("DELETE FROM webhooks WHERE id=#{id}")
    void delete(Long id);
    @Insert("INSERT INTO webhook_logs(webhook_id,event_type,event_id,status_code,success,message) VALUES(#{webhookId},#{eventType},#{eventId},#{statusCode},#{success},#{message})")
    void log(@Param("webhookId") Long webhookId, @Param("eventType") String eventType,
        @Param("eventId") String eventId, @Param("statusCode") Integer statusCode,
        @Param("success") boolean success, @Param("message") String message);
    @Select("SELECT id,webhook_id,event_type,event_id,status_code,success,message,created_at FROM webhook_logs ORDER BY id DESC LIMIT 100")
    List<WebhookLog> logs();
}
