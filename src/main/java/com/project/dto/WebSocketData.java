package com.project.dto;

public record WebSocketData(byte[] pcm, String sessionId, long timeStamp) {

    public WebSocketData(byte[] pcm, String sessionId) {
        this(pcm, sessionId, System.currentTimeMillis());
    }

    public boolean isMalformed() {
        return this.pcm == null || this.pcm.length == 0;
    }
}
