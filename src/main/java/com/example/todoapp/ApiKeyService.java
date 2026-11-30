package com.example.todoapp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
public class ApiKeyService {
    private final ApiKeyMapper mapper;
    private final SecureRandom random = new SecureRandom();

    public ApiKeyService(ApiKeyMapper mapper) { this.mapper = mapper; }

    public String issue(String name, String owner) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String key = "todo_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        mapper.insert(name, owner, hash(key));
        return key;
    }

    public ApiKeyMapper.KeyInfo authenticate(String key) {
        if (key == null || !key.matches("todo_[A-Za-z0-9_-]{43}")) return null;
        return mapper.findByHash(hash(key));
    }

    static String hash(String key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
