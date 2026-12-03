package com.project.dto.requests;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.util.StringUtils;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import org.springframework.ai.vectorstore.SearchRequest;

public record SearchRequestInternal(String query, String topK, String similarityThreshold) {

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static SearchRequestInternal fromString(String json) {
        try {
            JsonNode n = new ObjectMapper().readTree(json);
            return new SearchRequestInternal(
                    n.path("query").asText(),
                    n.path("topK").asText("3"),
                    n.has("similarityThreshold") ? n.get("similarityThreshold").asText()
                            : n.path("threshold").asText("0"));
        } catch (Exception e) {
            return new SearchRequestInternal(json, "3", "0");   // bare string: use it as the query
        }
    }

    public SearchRequest getSearchRequest() {
        return SearchRequest.builder()
                .query(query)
                .topK(StringUtils.parseInt(this.topK))
                .similarityThreshold(StringUtils.parseDouble(this.similarityThreshold))
                .build();
    }

    public static String getSchema() {
        return JsonSchemaGenerator.generateForType(SearchRequestInternal.class);
    }
}
