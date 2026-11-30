package com.example.todoapp;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ApiKeyMapper {
    record KeyInfo(Long id, String name, String owner, LocalDateTime createdAt) {}

    @Insert("INSERT INTO api_keys(name, owner, key_hash) VALUES(#{name}, #{owner}, #{hash})")
    void insert(@Param("name") String name, @Param("owner") String owner, @Param("hash") String hash);

    @Select("SELECT id, name, owner, created_at FROM api_keys WHERE key_hash = #{hash}")
    KeyInfo findByHash(String hash);

    @Select("SELECT id, name, owner, created_at FROM api_keys ORDER BY id DESC")
    List<KeyInfo> findAll();

    @Delete("DELETE FROM api_keys WHERE id = #{id}")
    int delete(long id);
}
