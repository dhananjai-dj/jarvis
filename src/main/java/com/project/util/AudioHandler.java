package com.project.util;

import com.project.dto.WebSocketData;
import com.project.service.Orchestrator;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;
import org.vosk.Model;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AudioHandler extends BinaryWebSocketHandler {

    private static final Logger logger = LoggerFactory.getLogger(AudioHandler.class);

    private final String X_API_KEY;
    private final Model model;
    private final Orchestrator orchestrator;

    private volatile AudioListener audioListener;
    private volatile WebSocketSession current;

    private final String sessionId = System.currentTimeMillis() + "";
    private final ExecutorService webhookProcesser = Executors.newSingleThreadExecutor();


    public AudioHandler(String xApiKey, Model model, Orchestrator orchestrator) {
        X_API_KEY = xApiKey;
        this.model = model;
        this.orchestrator = orchestrator;
    }

    @Override
    public synchronized void afterConnectionEstablished(@NonNull WebSocketSession session) throws IOException {
        if (!X_API_KEY.equals(session.getHandshakeHeaders().getFirst("X-Api-Key"))) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        if (current != null && current.isOpen()) current.close(CloseStatus.GOING_AWAY);
        if (audioListener != null) audioListener.close();
        current = session;
        audioListener = new AudioListener(model, orchestrator);
        logger.info("WS connected: id={}", session.getId());
    }

    @Override
    protected void handleBinaryMessage(@NonNull WebSocketSession session, @NonNull BinaryMessage message) {
        if (!session.isOpen()) return;
        ByteBuffer buf = message.getPayload();
        byte[] chunk = new byte[buf.remaining()];
        buf.get(chunk);
        if (chunk.length == 0) {
            return;
        }
        webhookProcesser.submit(() -> {
            AudioListener listener = audioListener; // local ref avoids NPE if closed meanwhile
            if (listener != null) {
                listener.feed(new WebSocketData(chunk, sessionId));
            }
        });
    }

    @Override
    public void handleTransportError(@NonNull WebSocketSession session, @NonNull Throwable ex) {
        logger.error("WS transport error id={}", session.getId(), ex);
    }

    @Override
    public synchronized void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        logger.info("WS closed: id={} code={} reason={} isCurrent={}",
                session.getId(), status.getCode(), status.getReason(), session == current);
        if (session != current) return;
        if (audioListener != null) audioListener.close();
        audioListener = null;
        current = null;
    }
}