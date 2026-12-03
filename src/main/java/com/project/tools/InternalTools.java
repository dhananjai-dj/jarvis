package com.project.tools;

import org.jspecify.annotations.NonNull;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.function.Function;

public class InternalTools implements ToolCallback {

    private final ToolDefinition toolDefinition;
    private final Function<String, String> handler;

    public InternalTools(ToolDefinition toolDefinition, Function<String, String> handler) {
        this.toolDefinition = toolDefinition;
        this.handler = handler;
    }

    @Override
    public @NonNull ToolDefinition getToolDefinition() {
        return this.toolDefinition;
    }

    @Override
    public @NonNull String call(@NonNull String toolInput) {
        try {
            return handler.apply(toolInput);
        } catch (Exception e) {
            return "{\"error\":\"" + this.toolDefinition.name() + " failed\"}";
        }
    }
}
