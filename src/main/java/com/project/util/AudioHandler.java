package com.project.util;

import com.project.service.Orchestrator;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class AudioHandler extends BinaryWebSocketHandler {


    private final String X_API_KEY;
    private final Orchestrator orchestrator;

    private static final Logger logger = LoggerFactory.getLogger(AudioHandler.class);
    private final AudioFormat format = new AudioFormat(16000, 16, 1, true, false);
    private final AtomicInteger count = new AtomicInteger(0);
    private final AtomicBoolean isNewSession = new AtomicBoolean();
    private final String sessionId = System.currentTimeMillis() + "";

    public AudioHandler(String xApiKey, Orchestrator orchestrator) {
        X_API_KEY = xApiKey;
        this.orchestrator = orchestrator;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        if (!X_API_KEY.equals(session.getHandshakeHeaders().getFirst("X-Api-Key"))) {
            session.close(CloseStatus.POLICY_VIOLATION);
        }
        count.set(count.get() + 1);
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, @NonNull BinaryMessage message) {
        if (!session.isOpen()) return;
        ByteBuffer buf = message.getPayload();
        byte[] chunk = new byte[buf.remaining()];
        buf.get(chunk);
        try {
            Files.write(Path.of(session.getId() + ".pcm"), chunk, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            logger.error("Error in processing the data from websocket {}", e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, @NonNull CloseStatus status) throws Exception {
        Path pcm = Path.of(session.getId() + ".pcm");
        if (!Files.exists(pcm)) return;
        String filePath = Constants.RECORDING_PATH_PREFIX + sessionId + "/" + count.get() + Constants.INPUT_RECORDING_FILE_NAME;
        Path wav = Path.of(filePath);
        Files.createDirectories(wav.getParent());
        try (AudioInputStream in = new AudioInputStream(
                Files.newInputStream(pcm), format, Files.size(pcm) / 2)) {
            AudioSystem.write(in, AudioFileFormat.Type.WAVE, wav.toFile());
        }
        Files.deleteIfExists(pcm);
        orchestrator.respond(wav.toFile(), sessionId, wav.getParent().toString(), isNewSession.get());
        logger.info("Saved to path {}", wav.toAbsolutePath());
    }
}