package com.project.tools;

import com.project.dto.requests.LightActionRequest;
import com.project.service.RoomGadgetsService;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
public class RoomTools {

    @Bean("LightControl")
    ToolCallback getToolForLightControl(RoomGadgetsService roomGadgetsService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("light-control")
                .description("To control the room light")
                .inputSchema(LightActionRequest.getSchema())
                .build();
        return new InternalTools(toolDefinition, roomGadgetsService::setColor);
    }
}
