package com.project.service;

import com.project.dto.JarvisResponse;
import com.project.dto.ToolRunResult;
import com.project.util.Constants;
import com.project.util.RateLimiter;
import com.project.util.StringUtils;
import com.project.util.Synthesizer;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class AiService {

    private static final Logger logger = LoggerFactory.getLogger(AiService.class);

    private final ChatClient secondaryAgent;
    private final ChatClient primaryAgent;
    private final RateLimiter rateLimiter;
    private final Synthesizer synthesizer;


    public AiService(RateLimiter rateLimiter, @Qualifier("primaryAgent") ChatClient primaryAgent, @Qualifier("secondaryAgent") ChatClient secondaryAgent, Synthesizer synthesizer) {
        this.rateLimiter = rateLimiter;
        this.synthesizer = synthesizer;
        this.primaryAgent = primaryAgent;
        this.secondaryAgent = secondaryAgent;
    }

    @CircuitBreaker(name = "aiService", fallbackMethod = "getResponseFromSecondaryAiAgent")
    public JarvisResponse getResponseFromAiAgent(String query, String prompt) {
        try {
            return executeLLMCall(primaryAgent, query, prompt, JarvisResponse.class);
        } catch (Exception e) {
            logger.error("Error in getting LLM Response from Primary Agent{}", e.getMessage());
        }
        throw new RuntimeException("Error in processing request");
    }

    public JarvisResponse getResponseFromSecondaryAiAgent(String query, String prompt, Throwable t) {
        try {
            return executeLLMCall(secondaryAgent, query, prompt, JarvisResponse.class);
        } catch (Exception e) {
            logger.error("Error in getting LLM Response from Secondary Agent{}", e.getMessage());
        }
        return JarvisResponse.defaultResponse();
    }

    public ToolRunResult performToolCalling(String query, List<ToolCallback> tools) {
        try {
            return executeLLMCall(primaryAgent, query, Constants.Prompts.TOOL_EXECUTION_SYSTEM_INSTRUCTION, tools, ToolRunResult.class);
        } catch (Exception e) {
            logger.info("Error in performing tool calling {}", e.getMessage());
        }
        return new ToolRunResult("Error in performing tool calling", true, true);
    }

    public <T> T executeLLMCall(String query, String prompt, Class<T> returnType) {
        try {
            return executeLLMCall(primaryAgent, query, prompt, null, returnType);
        } catch (Exception e) {
            logger.error("Error in executing LLM call {}", e.getMessage());
        }
        return null;
    }

    public <T> T executeLLMCall(ChatClient chatClient, String query, String prompt, Class<T> returnType) {
        return executeLLMCall(chatClient, query, prompt, null, returnType);
    }


    public <T> T executeLLMCall(ChatClient chatClient, String query, String prompt, List<ToolCallback> tools, Class<T> returnType) {
        if (!rateLimiter.consume(query + prompt)) {
            return null;
        }
        var promptSpec = chatClient.prompt()
                .system(prompt)
                .user(query);

        if (tools != null && !tools.isEmpty()) {
            promptSpec = promptSpec.tools(tools);
        }
        if (String.class.equals(returnType)) {
            return returnType.cast(promptSpec.call().content());
        }
        return promptSpec.call().entity(returnType);
    }
}
