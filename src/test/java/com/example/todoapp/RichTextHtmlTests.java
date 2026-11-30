package com.example.todoapp;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RichTextHtmlTests {
    @Test
    void keepsRequestedFormatsAndRejectsExecutableContent() {
        String html = "<h2>Heading</h2><p><strong>bold</strong><em>italic</em></p>"
                + "<ol><li>one</li></ol><ul><li>two</li></ul><pre><code>&lt;script&gt;</code></pre>"
                + "<a href='https://example.com' onclick='alert(1)'>safe</a>"
                + "<a href='javascript:alert(1)'>bad</a><img src=x onerror=alert(1)>"
                + "<script>alert(1)</script><svg onload=alert(1)></svg>";
        String clean = RichTextHtml.sanitize(html);
        assertThat(clean).contains("<h2>Heading</h2>", "<strong>bold</strong>", "<em>italic</em>",
                "<ol><li>one</li></ol>", "<ul><li>two</li></ul>", "<pre><code>&lt;script&gt;</code></pre>",
                "href=\"https://example.com\"")
                .doesNotContain("onclick", "onerror", "javascript:", "<script", "<img", "<svg");
        assertThat(RichTextHtml.sanitize(clean)).isEqualTo(clean);
        assertThat(RichTextHtml.sanitize(null)).isNull();
        assertThat(new RichTextHtml().render(null)).isEmpty();
    }

    @Test
    void sanitizesBeforeEveryServiceWrite() {
        TodoMapper mapper = mock(TodoMapper.class);
        TodoService service = new TodoService(mapper, mock(TodoHistoryMapper.class));
        Todo task = new Todo();
        task.setId(1L);
        String unsafe = "<p onclick='attack()'>Hello<script>attack()</script></p>";
        doAnswer(call -> {
            assertThat(((Todo) call.getArgument(0)).getDetail()).isEqualTo("<p>Hello</p>");
            return null;
        }).when(mapper).insert(any());
        doAnswer(call -> {
            assertThat(((Todo) call.getArgument(0)).getDetail()).isEqualTo("<p>Hello</p>");
            return null;
        }).when(mapper).update(any());
        doAnswer(call -> {
            List<Todo> batch = call.getArgument(0);
            assertThat(batch.getFirst().getDetail()).isEqualTo("<p>Hello</p>");
            return null;
        }).when(mapper).insertBatch(any());
        task.setDetail(unsafe);
        service.create(task);
        task.setDetail(unsafe);
        service.update(task);
        task.setDetail(unsafe);
        service.createBatch(List.of(task));
        verify(mapper).insert(task);
        verify(mapper).update(task);
        verify(mapper).insertBatch(List.of(task));
    }
}
