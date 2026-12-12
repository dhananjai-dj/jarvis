package com.project.service;

import com.project.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class TelegramBotService {

    private static final Logger logger = LoggerFactory.getLogger(TelegramBotService.class);

    private long offset = 0;
    private String telegramSessionId = "";


    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final Orchestrator orchestrator;


    @Value("${communication.telegram.ownerId}")
    private String telegramOwnerId;


    public TelegramBotService(ObjectMapper objectMapper, @Qualifier("telegramRestClient") RestClient restClient, Orchestrator orchestrator) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.orchestrator = orchestrator;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        telegramSessionId = "telegram:" + System.currentTimeMillis();
        Thread.ofPlatform().name("telegram-bot").start(this::process);
    }

    public void process() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                String command = getUpdate();
                if (command != null && !command.isEmpty()) {
                    String userQuery = String.join("\n", command);
                    orchestrator.saveUserConversation(telegramSessionId, userQuery, null);
                    String replyResponse = orchestrator.handleUserQuery(telegramSessionId, userQuery).result();
                    String response = sendTelegramReply(replyResponse);
                    logger.info("Replied to the query {} with response {} with status {}", command, replyResponse, response);
                }else{
                    logger.info("No new request came!!!");
                }
            } catch (Exception e) {
                logger.error("Error in processing telegram task {}", e.getMessage());
            }
        }
    }

    private String sendTelegramReply(String message) {
        return makeTelegramCall("sendMessage", Map.of("chat_id", telegramOwnerId, "text", message));
    }

    private String getUpdate() {
        List<String> commands = new ArrayList<>();
        try {
            String response = makeTelegramCall("getUpdates", Map.of("offset", offset, "timeout", 30));
            JsonNode results = parseJsonNode(response);
            if (results == null || results.isEmpty()) {
                return null;
            }
            for (JsonNode update : results) {
                offset = update.path("update_id").asLong() + 1;
                JsonNode message = update.path("message");
                String senderId = message.path("from").path("id").asString("");
                String chatId = message.path("chat").path("id").asString("");
                String text = message.path("text").asString("");
                boolean isBoss = StringUtils.isEqual(senderId, chatId, telegramOwnerId);
                if (isBoss && StringUtils.isNotEmpty(text)) {
                    commands.add(text);
                }
            }
        } catch (Exception e) {
            logger.error("Error in getting update from telegram {}", e.getMessage());
        }
        return commands.isEmpty() ? null : commands.toString();
    }

    private String makeTelegramCall(String method, Map<String, Object> body) {
        String status = "failure";
        String message;
        try {
            message = restClient.post().uri(method).body(body).retrieve().body(String.class);
            if (StringUtils.isEmpty(message)) {
                message = "Some error occurred";
            } else {
                status = "success";
            }
        } catch (Exception e) {
            message = "Error in processing because " + e.getMessage();
            logger.error("Error in making TelegramCall {}", e.getMessage());
        }
        return objectMapper.writeValueAsString(Map.of("status", status, "message", message));
    }

    private JsonNode parseJsonNode(String response) {
        try {
            String innerJson = objectMapper.readTree(response).get("message").asString();
            JsonNode telegramPayload = objectMapper.readTree(innerJson);
            return telegramPayload.get("result");
        } catch (Exception e) {
            logger.error("Error in parsing JsonNode {}", e.getMessage());
            return null;
        }
    }

}
