package com.example.todoapp;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/api-keys")
public class ApiKeyController {
    private final ApiKeyService service;
    private final ApiKeyMapper mapper;
    public ApiKeyController(ApiKeyService service, ApiKeyMapper mapper) {
        this.service = service; this.mapper = mapper;
    }
    public record IssueRequest(@NotBlank @Size(max = 100) String name) {}
    @PostMapping
    public ResponseEntity<Map<String, String>> issue(@Valid @RequestBody IssueRequest request, Principal principal) {
        return ResponseEntity.status(201).header("Cache-Control", "no-store")
                .body(Map.of("key", service.issue(request.name().strip(), principal.getName())));
    }
    @GetMapping
    public List<ApiKeyMapper.KeyInfo> list() { return mapper.findAll(); }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revoke(@PathVariable("id") long id) {
        return mapper.delete(id) == 0 ? ResponseEntity.notFound().build() : ResponseEntity.noContent().build();
    }
}
