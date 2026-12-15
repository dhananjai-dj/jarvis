package com.project.config;

import com.project.service.Orchestrator;
import com.project.util.AudioHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final Orchestrator orchestrator;
    @Value("${communication.websocket.x-api-key}")
    private String apiKey;

    public WebSocketConfig(Orchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new AudioHandler(apiKey, null, orchestrator), "/ws/audio");
    }
}