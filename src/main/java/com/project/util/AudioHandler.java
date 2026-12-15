package com.project.util;

import com.project.service.Orchestrator;
import org.jspecify.annotations.NonNull;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;
import org.vosk.Model;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class AudioHandler extends BinaryWebSocketHandler {


    private final String X_API_KEY;
    private final Model model;
    private final Orchestrator orchestrator;

    private AudioListener audioListener;
    private WebSocketSession current;

    private final AtomicInteger count = new AtomicInteger(0);
    private final AtomicBoolean isNewSession = new AtomicBoolean();
    private final String sessionId = System.currentTimeMillis() + "";

    public AudioHandler(String xApiKey, Model model, Orchestrator orchestrator) {
        X_API_KEY = xApiKey;
        this.model = model;
        this.orchestrator = orchestrator;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        if (!X_API_KEY.equals(session.getHandshakeHeaders().getFirst("X-Api-Key"))) {
            session.close(CloseStatus.POLICY_VIOLATION);
        }
        if (current != null && current.isOpen()) current.close(CloseStatus.GOING_AWAY);
        if (audioListener != null) audioListener.close();
        current = session;
        audioListener = new AudioListener(model);
        count.set(count.get() + 1);
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, @NonNull BinaryMessage message) {
        if (!session.isOpen()) return;
        ByteBuffer buf = message.getPayload();
        byte[] chunk = new byte[buf.remaining()];
        buf.get(chunk);
        if (orchestrator.isSpeaking()) {
            return;
        }
        String filePath = Constants.RECORDING_PATH_PREFIX + sessionId + "/" + count.get() + Constants.INPUT_RECORDING_FILE_NAME;
        Path path = audioListener.feed(chunk, filePath);
        if (path != null) {
            orchestrator.respond(path.toFile(), sessionId, path.getParent().toString(), isNewSession.get());
            count.set(count.get() + 1);
        }
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) throws Exception {
        if (session != current) return;
        audioListener.close();
        audioListener = null;
        current = null;
    }
}