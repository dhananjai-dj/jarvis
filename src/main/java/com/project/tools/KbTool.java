package com.project.tools;

import com.project.dto.SearchRequestInternal;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class KbTool implements ToolCallback {


    private static final Logger logger = LoggerFactory.getLogger(KbTool.class);

    private final VectorStore vectorStore;
    private final ObjectMapper objectMapper;
    private final ToolDefinition toolDefinition;


    public KbTool(VectorStore vectorStore, ObjectMapper objectMapper) {
        this.vectorStore = vectorStore;
        this.objectMapper = objectMapper;
        this.toolDefinition = ToolDefinition.builder()
                .name("KnowledgeBaseSearch")
                .description("Search the internal knowledge base")
                .inputSchema(SearchRequestInternal.getSchema())
                .build();

    }


    @Override
    public @NonNull ToolDefinition getToolDefinition() {
        return toolDefinition;
    }


    @Override
    public @NonNull String call(@NonNull String toolInput) {
        try {
            SearchRequest searchRequest = objectMapper
                    .readValue(toolInput, SearchRequestInternal.class)
                    .getSearchRequest();
            logger.info("Search Request values {}", searchRequest.toString());
            List<Document> similarDocuments = vectorStore.similaritySearch(searchRequest);
            List<Map<String, Object>> results = new ArrayList<>();
            for (Document document : similarDocuments) {
                results.add(Map.of(
                        "content", Objects.toString(document.getText(), ""),
                        "metadata", document.getMetadata()));
            }
            logger.info("Response from tool {}", results);
            return objectMapper.writeValueAsString(Map.of("results", results));
        } catch (Exception e) {
            logger.error("Error in fetching data from Vector DataBase", e);
            return "{\"error\":\"knowledge base search failed\"}";
        }
    }
}
