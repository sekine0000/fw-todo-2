package com.example.todoapp;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
@Transactional(rollbackFor = Exception.class)
public class OperationHistoryService {
    private final OperationHistoryMapper mapper;
    private final ObjectMapper json;
    public OperationHistoryService(OperationHistoryMapper mapper, ObjectMapper json) {
        this.mapper = mapper;
        this.json = json;
    }
    @Transactional(readOnly = true)
    public List<OperationHistory> list(long page) { return mapper.list(Math.max(0, Math.min(page, 1000000)) * 100); }
    public void record(String type, List<Todo> before, List<Todo> after) {
        if (before.equals(after)) return;
        var history = new OperationHistory();
        history.setOperationType(type);
        history.setBeforeData(json.writeValueAsString(before));
        history.setAfterData(json.writeValueAsString(after));
        mapper.insert(history);
    }
    public void undo(Long id) {
        OperationHistory history = mapper.lock(id);
        if (history == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "履歴が見つかりません");
        if (!history.isUndoable()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Undoは操作後5分以内に一度だけ実行できます");
        var before = Arrays.asList(json.readValue(history.getBeforeData(), Todo[].class));
        var after = Arrays.asList(json.readValue(history.getAfterData(), Todo[].class));
        for (Todo expected : after) {
            Todo current = mapper.lockTask(expected.getId());
            if (!expected.equals(current)) throw new ResponseStatusException(HttpStatus.CONFLICT, "タスクが変更されています。画面を再読み込みしてください");
            if (expected.getParentId() == null) {
                var children = after.stream().filter(t -> expected.getId().equals(t.getParentId())
                        && t.getDeletedAt() == null && !Boolean.TRUE.equals(t.getArchived()))
                        .map(Todo::getId).sorted().toList();
                if (!children.equals(mapper.lockActiveChildIds(expected.getId())))
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "サブタスクが変更されています");
            }
        }
        if (!history.isUndoable()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Undoの有効期限が切れました");
        for (Todo original : before) {
            if (mapper.restore(original) != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "タスクが見つかりません");
        }
        mapper.markUndone(id);
    }
}
