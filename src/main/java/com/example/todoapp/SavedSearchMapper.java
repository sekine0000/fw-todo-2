package com.example.todoapp;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SavedSearchMapper {
    @Select("SELECT id, name, conditions, use_count AS useCount FROM saved_searches ORDER BY use_count DESC, id ASC")
    List<SavedSearch> list();

    @Select("SELECT id, name, conditions, use_count AS useCount FROM saved_searches WHERE id = #{id}")
    SavedSearch find(long id);

    @Insert("INSERT INTO saved_searches (name, conditions) VALUES (#{name}, #{conditions})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(SavedSearch search);

    @Update("UPDATE saved_searches SET use_count = use_count + 1 WHERE id = #{id}")
    int incrementUsage(long id);
}
