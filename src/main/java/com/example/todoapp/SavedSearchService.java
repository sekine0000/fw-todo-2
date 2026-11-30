package com.example.todoapp;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
@Transactional
public class SavedSearchService {
    private final SavedSearchMapper mapper;
    private final ObjectMapper json;
    public SavedSearchService(SavedSearchMapper mapper, ObjectMapper json) {
        this.mapper = mapper;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<SavedSearch> list() { return mapper.list(); }

    public SavedSearch save(String name, SearchConditions conditions) {
        if (name == null || name.isBlank() || name.strip().length() > 100 || conditions == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "検索名と検索条件を確認してください");
        var search = new SavedSearch();
        search.setName(name.strip());
        search.setConditions(json.writeValueAsString(conditions));
        mapper.insert(search);
        return search;
    }

    public SearchConditions execute(long id) {
        var search = mapper.find(id);
        if (search == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "保存済み検索が見つかりません");
        var conditions = json.readValue(search.getConditions(), SearchConditions.class);
        mapper.incrementUsage(id);
        return conditions;
    }
}
