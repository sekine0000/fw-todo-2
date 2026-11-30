package com.example.todoapp;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

/** Shared allowlist for stored descriptions and legacy content rendered as HTML. */
public class RichTextHtml {
    public static String sanitize(String html) {
        if (html == null) return null;
        Safelist allowed = new Safelist()
                .addTags("p", "br", "strong", "b", "em", "i", "ol", "ul", "li",
                        "h1", "h2", "h3", "h4", "h5", "h6", "a", "pre", "code")
                .addAttributes("a", "href", "title")
                .addProtocols("a", "href", "http", "https", "mailto")
                .addEnforcedAttribute("a", "rel", "nofollow noopener noreferrer");
        return Jsoup.clean(html, "", allowed, new Document.OutputSettings().prettyPrint(false));
    }

    public String render(String html) {
        return html == null ? "" : sanitize(html);
    }
}
