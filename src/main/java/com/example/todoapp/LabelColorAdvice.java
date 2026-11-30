package com.example.todoapp;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class LabelColorAdvice {
    private final ObjectProvider<LabelColorService> services;
    public LabelColorAdvice(ObjectProvider<LabelColorService> services) { this.services = services; }
    @ModelAttribute("labelColorStyle")
    public String style() {
        var service = services.getIfAvailable();
        return LabelColorService.css(service == null ? LabelColorService.DEFAULTS
                : service.colors());
    }
}
