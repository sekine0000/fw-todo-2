package com.example.todoapp.aspect;

import com.example.todoapp.*;
import java.util.*;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Runs inside TodoService's transaction, including parent task changes. */
@Aspect
@Component
@Order(Integer.MAX_VALUE)
public class OperationHistoryAspect {
    private final TodoMapper todos;
    private final OperationHistoryMapper mapper;
    private final OperationHistoryService history;
    public OperationHistoryAspect(TodoMapper todos, OperationHistoryMapper mapper, OperationHistoryService history) {
        this.todos = todos;
        this.mapper = mapper;
        this.history = history;
    }
    @Around("(execution(* com.example.todoapp.TodoService.*(..)) || execution(* com.example.todoapp.KanbanService.*(..))) && @annotation(action)")
    public Object record(ProceedingJoinPoint point, Auditable action) throws Throwable {
        if (!(action.action().equals("UPDATE") || action.action().equals("DELETE")
                || action.action().equals("TOGGLE_PINNED") || action.action().equals("RESTORE"))) return point.proceed();
        Set<Long> roots = new TreeSet<>();
        Object arg = point.getArgs()[0];
        List<?> ids = arg instanceof List<?> list ? list : Collections.singletonList(arg instanceof Todo todo ? todo.getId() : arg);
        for (Object value : ids) {
            if (!(value instanceof Long id)) continue;
            Todo task = todos.findForAudit(id);
            if (task != null) roots.add(task.getParentId() == null ? id : task.getParentId());
        }
        List<Todo> before = new ArrayList<>();
        for (Long root : roots) {
            Todo task = mapper.lockTask(root);
            if (task != null) before.add(task);
            before.addAll(todos.findSubtasksForUpdate(root));
        }
        Object result = point.proceed();
        List<Todo> after = before.stream().map(t -> todos.findForAudit(t.getId())).toList();
        history.record(action.action(), before, after);
        return result;
    }
}
