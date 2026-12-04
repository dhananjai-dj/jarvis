package com.project.dto.requests;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import tools.jackson.databind.ObjectMapper;

public record FileActionRequest(String fileName, String folderName, String path, String content, String searchKey) {
    public static String getSchema() {
        return JsonSchemaGenerator.generateForType(FileActionRequest.class);
    }
    private static final ObjectMapper MAPPER = new ObjectMapper();
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static FileActionRequest fromJsonString(String json) {
        try {
            return MAPPER.readValue(json, FileActionRequest.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid FileActionRequest JSON: " + json, e);
        }
    }

}


