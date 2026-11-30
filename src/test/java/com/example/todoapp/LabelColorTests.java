package com.example.todoapp;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LabelColorTests {
    @Test void mergesOnlyValidStoredOverridesAndValidatesWrites() {
        var mapper = mock(LabelColorMapper.class);
        var service = new LabelColorService(mapper);
        when(mapper.find()).thenReturn(List.of(
                new LabelColorMapper.ColorRow("priority-high", "#112233"),
                new LabelColorMapper.ColorRow("status-done", "red;display:none"),
                new LabelColorMapper.ColorRow("unknown", "#123456")));
        assertEquals("#112233", service.colors().get("priority-high"));
        assertEquals("#15803d", service.colors().get("status-done"));
        assertEquals(6, service.colors().size());
        service.save("priority-high", "#AABBCC");
        verify(mapper).save("priority-high", "#aabbcc");
        assertThrows(ResponseStatusException.class, () -> service.save("unknown", "#112233"));
        assertThrows(ResponseStatusException.class, () -> service.save("status-done", "red"));

    }
}
