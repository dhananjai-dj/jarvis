package com.project.config;

import com.project.service.Orchestrator;
import com.project.util.AudioHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;

import java.io.IOException;

@Configuration
@EnableWebSocket
@EnableAsync
public class WebSocketConfig implements WebSocketConfigurer {

    private final Model model;
    private final Orchestrator orchestrator;
    @Value("${communication.websocket.x-api-key}")
    private String apiKey;


    public WebSocketConfig(Model model, Orchestrator orchestrator) {
        this.model = model;
        this.orchestrator = orchestrator;
    }

    @Bean
    static Model voskModel(@Value("${communication.voice-detector}") String path) throws IOException {
        LibVosk.setLogLevel(LogLevel.WARNINGS);
        return new Model(path);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new AudioHandler(apiKey, model, orchestrator), "/ws/audio");
    }
}