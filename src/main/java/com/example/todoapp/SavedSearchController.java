package com.example.todoapp;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/saved-searches", "/ui-api/saved-searches"})
public class SavedSearchController {
    private final SavedSearchService service;
    public SavedSearchController(SavedSearchService service) { this.service = service; }
    public record SaveRequest(@NotBlank @Size(max = 100) String name,
                              @NotNull @Valid SearchConditions conditions) {}

    @GetMapping
    public List<SavedSearch> list() { return service.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SavedSearch save(@Valid @RequestBody SaveRequest request) {
        return service.save(request.name(), request.conditions());
    }

    @PostMapping("/{id}/execute")
    public SearchConditions execute(@PathVariable long id) { return service.execute(id); }
}
