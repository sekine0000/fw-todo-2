package com.example.todoapp;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LabelColorService {
    public static final Map<String, String> DEFAULTS;
    public static final Map<String, String> NAMES = Map.of("priority-high", "優先度：高", "priority-medium", "優先度：中",
            "priority-low", "優先度：低", "status-todo", "未着手・未完了", "status-progress", "進行中", "status-done", "完了");
    static {
        var defaults = new LinkedHashMap<String, String>();
        defaults.put("priority-high", "#b91c1c");
        defaults.put("priority-medium", "#854d0e");
        defaults.put("priority-low", "#166534");
        defaults.put("status-todo", "#475569");
        defaults.put("status-progress", "#1d4ed8");
        defaults.put("status-done", "#15803d");
        DEFAULTS = Collections.unmodifiableMap(defaults);
    }
    private final LabelColorMapper mapper;
    public LabelColorService(LabelColorMapper mapper) { this.mapper = mapper; }
    public Map<String, String> colors() {
        var colors = new LinkedHashMap<>(DEFAULTS);
        for (var row : mapper.find()) {
            if (DEFAULTS.containsKey(row.labelKey()) && valid(row.color())) colors.put(row.labelKey(), row.color());
        }
        return colors;
    }
    private static boolean valid(String color) { return color != null && color.matches("#[0-9a-fA-F]{6}"); }
    private void checkKey(String key) {
        if (!DEFAULTS.containsKey(key)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不明なラベルです");
    }
    public void save(String key, String color) {
        checkKey(key);
        if (!valid(color)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "色は#RRGGBBで指定してください");
        mapper.save(key, color.toLowerCase(Locale.ROOT));
    }
    public void reset(String key) { checkKey(key); mapper.reset(key); }
    public void resetAll() { mapper.resetAll(); }
    public static String css(Map<String, String> colors) {
        var css = new StringBuilder();
        colors.forEach((key, color) -> css.append("--label-").append(key).append(':').append(color).append(';'));
        return css.toString();
    }
}
