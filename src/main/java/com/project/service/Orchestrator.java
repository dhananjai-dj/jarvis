package com.project.service;

import com.google.common.io.Files;
import com.project.dao.entities.Conversation;
import com.project.dao.entities.Role;
import com.project.dto.requests.RAGRequest;
import com.project.dto.response.JarvisResponse;
import com.project.util.Constants;
import com.project.util.PiiMasker;
import com.project.util.StringUtils;
import com.project.util.Synthesizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class Orchestrator {
    private static final Logger logger = LoggerFactory.getLogger(Orchestrator.class);


    private final File errorMessageFile = new File("error_message.wav");

    private final AiService aiService;
    private final S3Service s3Service;
    private final RAGService ragService;
    private final Synthesizer synthesizer;
    private final CacheService cacheService;
    private final SessionService sessionService;
    private final RecordingService recordingService;
    private final ConversationService conversationService;
    private final QueryExecutionService queryExecutionService;
    private final OpenAiAudioTranscriptionModel transcriptionModel;


    public Orchestrator(AiService aiService, S3Service s3Service, RAGService ragService, Synthesizer synthesizer, QueryExecutionService queryExecutionService, CacheService cacheService, SessionService sessionService, ConversationService conversationService, RecordingService recordingService, OpenAiAudioTranscriptionModel transcriptionModel) {
        this.aiService = aiService;
        this.s3Service = s3Service;
        this.ragService = ragService;
        this.synthesizer = synthesizer;
        this.cacheService = cacheService;
        this.sessionService = sessionService;
        this.recordingService = recordingService;
        this.transcriptionModel = transcriptionModel;
        this.conversationService = conversationService;
        this.queryExecutionService = queryExecutionService;
    }

    public void respond(File wav, String sessionId, String filePath, boolean isNewSession) {
        respond(null, wav, sessionId, filePath, isNewSession);
    }

    public void respond(Resource audio, File wav, String sessionId, String filePath, boolean isNewSession) {
        synthesizer.resetStop();
        Thread waitingThread = new Thread(
                () -> {
                    try {
                        Thread.sleep(5000);
                        synthesizer.playWaitingMessage();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
        );
        waitingThread.start();
        try {
            String userQuery = getUserQuery(filePath, audio, wav);
            saveUserConversation(sessionId, userQuery, filePath);
            JarvisResponse llmOutput = handleUserQuery(sessionId, userQuery);
            logger.info("Output from ml: {}", llmOutput);
            String jarvisReply = PiiMasker.unMaskValue(llmOutput.result());
            stopWaitingThread(waitingThread);
            synthesizer.synthesize(jarvisReply, filePath);
        } catch (Exception e) {
            stopWaitingThread(waitingThread);
            synthesizer.speak(errorMessageFile);
            logger.error("Error in responding", e);
        }
    }

    public void startRecording(String sessionId, int conversationCount) {
        logger.info("Recording started for the session {} with conversation of count {}", sessionId, conversationCount);
        recordingService.startRecording();
    }

    public File stopRecording(String sessionId, int conversationCount) {
        logger.info("Recording stopped for the session {} with conversation of count {}", sessionId, conversationCount);
        return recordingService.stopRecording();
    }

    public void stopSpeech() {
        synthesizer.stopSpeaking();
    }

    public void saveSummary(String sessionId) {
        try {
            RAGRequest summary = getSessionSummary(sessionId);
            sessionService.saveSessionSummary(sessionId, summary.content());
            ragService.uploadFile(summary);
        } catch (Exception e) {
            logger.error("Error in saving the summary", e);
        }
    }

    public JarvisResponse handleUserQuery(String sessionId, String userQuery) {
        String history = getHistoryBlock(sessionId);
        String combined = combine(history, userQuery);
        JarvisResponse result = queryExecutionService.processUserQuery(combined, userQuery, history);
        conversationService.saveConversation(sessionId, result);
        return result;
    }


    public void saveUserConversation(String sessionId, String userQuery, String filePath) {
        Conversation userConversation = Conversation.builder()
                .isLLMSuccess(false)
                .message(userQuery)
                .role(Role.USER)
                .sessionId(sessionId)
                .filePath(filePath)
                .build();
        conversationService.saveConversation(userConversation);
    }

    private String getUserQuery(String filePath, Resource audio, File wav) {
        String userQuery = null;
        try {
            if (audio != null) {
                userQuery = transcriptionModel.transcribe(audio);
                s3Service.uploadAudioFile(filePath, audio.getContentAsByteArray());
            } else {
                userQuery = transcriptionModel.transcribe(new FileSystemResource(wav));
                s3Service.uploadAudioFile(filePath, Files.toByteArray(wav));
            }
            if (StringUtils.isEmpty(userQuery)) {
                throw new RuntimeException("Empty transcriber response !!!");
            }
            userQuery = PiiMasker.maskValue(userQuery);
        } catch (Exception e) {
            logger.error("Error in fetching user query {}", e.getMessage());
        }
        return userQuery;
    }

    private String getHistoryBlock(String sessionId) {
        try {
            List<Conversation> previousConversations = getPreviousConversation(sessionId);
            return "Previous Conversion History:[\n"
                    + StringUtils.parseConversationListToString(previousConversations)
                    + "\n]";
        } catch (Exception e) {
            logger.error("Error in getting previous conversation from cache", e);
            return "";
        }
    }

    private String combine(String historyBlock, String currentMessage) {
        if (historyBlock == null || historyBlock.isEmpty()) {
            return currentMessage;
        }
        return historyBlock + "\n Current User message \n" + currentMessage;
    }

    private List<Conversation> getPreviousConversation(String sessionId) {
        List<Conversation> previousConversation = new ArrayList<>();
        try {
            previousConversation = cacheService.getSessionConversation(sessionId);
            if (previousConversation == null) {
                logger.info("Trying to fetch value from db");
                previousConversation = conversationService.getAllConversationOfTheSession(sessionId);
            }
            return previousConversation;
        } catch (Exception e) {
            logger.error("Error in fetching the previous conversation", e);
        }
        return previousConversation;
    }

    private RAGRequest getSessionSummary(String sessionId) {
        RAGRequest result = null;
        try {
            List<Conversation> conversationList = conversationService.getAllConversationOfTheSession(sessionId);
            if (conversationList != null) {
                String combinedConversationString = StringUtils.parseConversationListToString(conversationList);
                String summary = aiService.executeLLMCall(combinedConversationString, Constants.Prompts.SESSION_SUMMARY_INSTRUCTION, String.class);
                if (StringUtils.isNotEmpty(summary)) {
                    Map<String, Object> metaData = new HashMap<>();
                    metaData.put("sessionId", sessionId);
                    metaData.put("Timestamp", LocalDateTime.now().toString());
                    result = new RAGRequest(null, summary, metaData);
                }
            }
        } catch (Exception e) {
            logger.error("Error in generating summary for the session with session Id {}", sessionId, e);
        }
        return result;
    }

    private void stopWaitingThread(Thread waitingThread) {
        try {
            if (waitingThread != null) {
                if (waitingThread.isAlive()) {
                    waitingThread.interrupt();
                }
                synthesizer.stopSpeaking();
            }
        } catch (Exception e) {
            logger.info("Error in stopping waiting thread {}", e.getMessage());
        }
    }
}