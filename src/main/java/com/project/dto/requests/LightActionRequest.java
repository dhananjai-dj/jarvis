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

        if (dimming != null && dimming >= 10 && dimming <= 100) params.put("dimming", dimming);

        boolean hasTemp = temp != null && temp >= 2200 && temp <= 6500;
        boolean hasScene = sceneId != null && sceneId >= 1 && sceneId <= 32;
        boolean hasColour = red != null && green != null && blue != null
                && (red + green + blue) > 0;

        if (hasTemp) {
            params.put("temp", temp);
        } else if (hasScene) {
            params.put("sceneId", sceneId);
        } else if (hasColour) {
            params.put("r", red);
            params.put("g", green);
            params.put("b", blue);
        }

        return MAPPER.writeValueAsString(Map.of("method", "setPilot", "params", params));
    }

    public static String getSchema() {
        return JsonSchemaGenerator.generateForType(LightActionRequest.class);
    }
}