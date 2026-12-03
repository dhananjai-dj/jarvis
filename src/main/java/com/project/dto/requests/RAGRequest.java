package com.project.dto.requests;

import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public record RAGRequest(MultipartFile file, String content, Map<String, Object> metaData) {
}
