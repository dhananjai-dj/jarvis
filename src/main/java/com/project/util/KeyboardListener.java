package com.project.util;

import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import com.project.dto.EventStateObject;
import com.project.service.Orchestrator;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;


@Service
@Deprecated
public class KeyboardListener implements CommandLineRunner, NativeKeyListener {

    private static final Logger logger = LoggerFactory.getLogger(KeyboardListener.class);

    private final Orchestrator orchestrator;
    private final EventStateObject eventStateObject;

    private final AtomicBoolean recording = new AtomicBoolean();

    public KeyboardListener(Orchestrator orchestrator, EventStateObject eventStateObject) {
        this.orchestrator = orchestrator;
        this.eventStateObject = eventStateObject;
    }

    @Override
    public void run(String @NonNull ... args) throws Exception {
        java.util.logging.Logger logger = java.util.logging.Logger.getLogger(GlobalScreen.class.getPackage().getName());
        logger.setLevel(java.util.logging.Level.WARNING);
        GlobalScreen.registerNativeHook();
        GlobalScreen.addNativeKeyListener(this);
        logger.info("Press and hold s to record");
    }

    @Override
    public void nativeKeyPressed(NativeKeyEvent event) {
        if (event.getKeyCode() == NativeKeyEvent.VC_ALT && event.getKeyLocation() == NativeKeyEvent.KEY_LOCATION_RIGHT && !recording.get()) {
            if (eventStateObject.isSessionTerminated()) {
                eventStateObject.activateNewSession();
            }
            eventStateObject.incrementCount();
            try {
                logger.info("Recording started");
                orchestrator.stopSpeech();
                orchestrator.startRecording(eventStateObject);
                recording.set(true);
            } catch (Exception e) {
                logger.error("Error in starting the recording {}", e.getMessage());
            }
        } else if (event.getKeyCode() == NativeKeyEvent.VC_ESCAPE && !recording.get() && !eventStateObject.isSessionTerminated()) {
            PiiMasker.clear();
            orchestrator.saveSummary(eventStateObject.getSessionId() + "");
            orchestrator.stopSpeech();
            eventStateObject.terminateSession();
        }
    }

    @Override
    public void nativeKeyReleased(NativeKeyEvent event) {
        if (event.getKeyCode() == NativeKeyEvent.VC_ALT && event.getKeyLocation() == NativeKeyEvent.KEY_LOCATION_RIGHT && recording.get()) {
            try {
                logger.info("Recording stopped. Transcribing...");
                var wav = orchestrator.stopRecording(eventStateObject);
                byte[] audioBytes = Files.readAllBytes(wav.toPath());
                String filePath = eventStateObject.getSessionId() + "/" + eventStateObject.getCount() + "/";
                Resource audio = new ByteArrayResource(audioBytes) {
                    @Override
                    public String getFilename() {
                        return "audio.wav";
                    }
                };
                new Thread(() -> orchestrator.respond(audio, eventStateObject.getSessionId() + "", filePath)).start();
                recording.set(false);
            } catch (Exception e) {
                logger.error("Error in stopping the recording {}", e.getMessage());
            }
        }
    }

    @Override
    public void nativeKeyTyped(NativeKeyEvent e) {
        // required by the interface, not needed for our use case
    }
}