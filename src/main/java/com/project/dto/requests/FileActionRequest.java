package com.project.dto.requests;

import org.springframework.ai.util.json.schema.JsonSchemaGenerator;

public record FileActionRequest(String fileName, String folderName, String path, String content, String searchKey) {
    public static String getSchema() {
        return JsonSchemaGenerator.generateForType(FileActionRequest.class);
    }
}


