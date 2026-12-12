package com.project.dto.requests;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record LightActionRequest(
        Boolean state,
        Integer dimming,
        Integer red,
        Integer green,
        Integer blue,
        Integer temp,
        Integer sceneId) {

    private record Command(String method, LightActionRequest params) {
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static LightActionRequest fromJsonString(String json) {
        try {
            return MAPPER.readValue(json, LightActionRequest.class);
        } catch (JacksonException e) {
            throw new IllegalArgumentException(
                    "Invalid LightParams JSON: " + e.getOriginalMessage(), e);
        }
    }

    public String toCommandJson() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("state", state == null || state);
        if (dimming != null) params.put("dimming", dimming);

        if (red != null && green != null && blue != null) {
            params.put("r", red);
            params.put("g", green);
            params.put("b", blue);
        } else if (sceneId != null) {
            params.put("sceneId", sceneId);
        } else if (temp != null) {
            params.put("temp", temp);
        }

        return MAPPER.writeValueAsString(Map.of("method", "setPilot", "params", params));
    }

    public static String getSchema() {
        return JsonSchemaGenerator.generateForType(LightActionRequest.class);
    }
}