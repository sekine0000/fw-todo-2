package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.apache.ibatis.session.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownMemoTests {
    private final MarkdownMemo markdown = new MarkdownMemo();

    @Test void rendersCommonMarkAndHandlesEmptyNotes() {
        assertThat(markdown.render(null)).isEmpty();
        assertThat(markdown.render("")).isEmpty();
        assertThat(markdown.render("## 見出し\n\n**太字**\n\n- 項目\n\n[リンク](https://example.com)\n\n```\n<script>\n```"))
                .contains("<h2>見出し</h2>", "<strong>太字</strong>", "<ul>", "<li>項目</li>",
                        "href=\"https://example.com\"", "<pre><code>&lt;script&gt;");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<script>alert(1)</script>",
        "<img src=x onerror=alert(1)>",
        "[click](javascript:alert%281%29)",
        "<a href='jav&#x61;script:alert(1)' onclick='alert(1)'>click</a>",
        "<svg onload=alert(1)><a href='javascript:alert(1)'>click</a></svg>",
        "<iframe srcdoc='<script>alert(1)</script>'></iframe>",
        "<p style='background:url(javascript:alert(1))'>text</p>"
    })
    void removesExecutableMarkup(String payload) {
        assertThat(markdown.render(payload)).doesNotContain("<script", "<img", "onerror", "onclick",
                "javascript:", "<svg", "onload", "<iframe", "style=");
    }

    @Test void upgradesSchemaAndRoundTripsLongMarkdownThroughMyBatis() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:memo;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE todos (id BIGINT AUTO_INCREMENT PRIMARY KEY, parent_id BIGINT, "
                + "display_order INT DEFAULT 0, title VARCHAR(255), detail VARCHAR(255), category VARCHAR(255), "
                + "priority INT, due_date DATE, completed BOOLEAN DEFAULT FALSE, completed_at TIMESTAMP, "
                + "created_at TIMESTAMP, updated_at TIMESTAMP, archived BOOLEAN DEFAULT FALSE, deleted_at TIMESTAMP)");
        jdbc.update("INSERT INTO todos (title, detail) VALUES ('existing', 'legacy note')");
        var initializer = new MemoSchemaInitializer(ds);
        initializer.afterPropertiesSet();
        initializer.afterPropertiesSet();
        var richTextInitializer = new RichTextSchemaInitializer(ds);
        richTextInitializer.afterPropertiesSet();
        richTextInitializer.afterPropertiesSet();
        assertThat(jdbc.queryForObject("SELECT detail FROM todos WHERE id=1", String.class)).isEqualTo("legacy note");
        assertThat(jdbc.queryForObject("SELECT memo FROM todos WHERE id=1", String.class)).isNull();
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(ds);
        var configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        factory.setConfiguration(configuration);
        factory.setMapperLocations(new ClassPathResource("mapper/TodoMapper.xml"));
        var mapper = new SqlSessionTemplate(factory.getObject()).getMapper(TodoMapper.class);
        var todo = new Todo();
        todo.setTitle("Markdown task");
        todo.setCategory("デザイン");
        todo.setPriority(2);
        todo.setCompleted(false);
        String source = "## メモ\n\n**太字**\n- 項目\n".repeat(100) + "<script>alert(1)</script>";
        todo.setMemo(source);
        todo.setDetail("<p><strong>説明</strong></p>".repeat(100));
        mapper.insert(todo);
        assertThat(mapper.findById(todo.getId()).getDetail()).isEqualTo(todo.getDetail());
        assertThat(mapper.findById(todo.getId()).getMemo()).isEqualTo(source);
        todo.setMemo("updated\n\n[link](https://example.com)");
        mapper.update(todo);
        assertThat(mapper.findById(todo.getId()).getMemo()).isEqualTo(todo.getMemo());
        todo.setMemo("");
        mapper.update(todo);
        assertThat(mapper.findById(todo.getId()).getMemo()).isEmpty();
    }
}
