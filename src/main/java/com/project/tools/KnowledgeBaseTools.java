package com.project.tools;

import com.project.dto.requests.SearchRequestInternal;
import com.project.service.RAGService;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
public class KnowledgeBaseTools {

    @Bean("KnowledgeBaseSearch")
    ToolCallback getToolForKbSearch(RAGService ragService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("KnowledgeBaseSearch")
                .description("Search the internal knowledge base")
                .inputSchema(SearchRequestInternal.getSchema())
                .build();
        return new InternalTools(toolDefinition, ragService::searchKnowledgeBase);
    }

}
