package com.example.todoapp;

import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.stereotype.Service;

/** Converts untrusted Markdown into HTML safe for the confirmation and detail views. */
@Service("markdownMemo")
public class MarkdownMemo {
    private final Parser parser = Parser.builder().build();
    private final HtmlRenderer renderer = HtmlRenderer.builder().build();
    private final PolicyFactory policy = new HtmlPolicyBuilder()
            .allowElements("p", "br", "hr", "h1", "h2", "h3", "h4", "h5", "h6",
                    "strong", "em", "ul", "ol", "li", "blockquote", "pre", "code", "a")
            .allowAttributes("href", "title").onElements("a")
            .allowUrlProtocols("http", "https", "mailto")
            .requireRelNofollowOnLinks()
            .toFactory();

    public String render(String markdown) {
        if (markdown == null || markdown.isEmpty()) return "";
        return policy.sanitize(renderer.render(parser.parse(markdown)));
    }
}
