package com.example.todoapp;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface LabelColorMapper {
    // Keep the existing schema compatible; this fixed scope stores application-wide settings.
    record ColorRow(String labelKey, String color) {}
    @Select("SELECT label_key AS labelKey, color FROM label_colors WHERE user_id = 'application'")
    List<ColorRow> find();
    @Insert("INSERT INTO label_colors(user_id,label_key,color) VALUES('application',#{key},#{color}) ON DUPLICATE KEY UPDATE color = #{color}")
    void save(@Param("key") String key, @Param("color") String color);
    @Delete("DELETE FROM label_colors WHERE user_id = 'application' AND label_key = #{key}")
    void reset(@Param("key") String key);
    @Delete("DELETE FROM label_colors WHERE user_id = 'application'")
    void resetAll();
}
