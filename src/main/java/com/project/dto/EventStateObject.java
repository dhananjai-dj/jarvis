package com.project.dto;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

@Component
public class EventStateObject {

    private final AtomicInteger count = new AtomicInteger();
    private final AtomicLong sessionId = new AtomicLong(System.currentTimeMillis());
    private final AtomicBoolean isSessionTerminated = new AtomicBoolean();

    public void incrementCount() {
        count.incrementAndGet();
    }

    public int getCount() {
        return count.get();
    }

    public long getSessionId() {
        return sessionId.get();
    }

    public void activateNewSession(){
        sessionId.set(System.currentTimeMillis());
        isSessionTerminated.set(false);
    }

    public boolean isSessionTerminated() {
        return isSessionTerminated.get();
    }


    public void terminateSession() {
        isSessionTerminated.set(true);
        sessionId.set(0);
        count.set(0);
    }
}