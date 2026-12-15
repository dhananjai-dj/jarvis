package com.project.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.vosk.Model;
import org.vosk.Recognizer;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class AudioListener {

    private static final String WAKE_WORD = "jarvis";
    private static final double SPEECH_RMS = 500;
    private static final int SILENCE_CHUNKS = 15;
    private static final int MAX_CHUNKS = 150;
    private static final int NO_SPEECH_CHUNKS = 50;

    private static final Logger logger = LoggerFactory.getLogger(AudioListener.class);
    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(16000, 16, 1, true, false);


    private final Recognizer recognizer;
    private final ByteArrayOutputStream binaryOutputStream = new ByteArrayOutputStream();

    private boolean recording, heardSpeech;
    private int chunks, silent;

    public AudioListener(Model model) {
        this.recognizer = new Recognizer(model, 16000f, "[\"" + WAKE_WORD + "\", \"[unk]\"]");
    }

    public Path feed(byte[] pcm, String filePath) {
        try {
            if (!recording) {
                String json = recognizer.acceptWaveForm(pcm, pcm.length)
                        ? recognizer.getResult()
                        : recognizer.getPartialResult();
                if (!json.contains(WAKE_WORD)) {
                    return null;
                }
                recognizer.reset();
                recording = true;
                heardSpeech = false;
                chunks = silent = 0;
                binaryOutputStream.reset();
                logger.info("Wakeup word detected on the sentence {}", json);
            }

            binaryOutputStream.write(pcm);
            chunks++;
            if (rms(pcm) > SPEECH_RMS) {
                heardSpeech = true;
                silent = 0;
            } else {
                silent++;
            }
            boolean finished = (heardSpeech && silent >= SILENCE_CHUNKS) || chunks >= MAX_CHUNKS;
            boolean gaveUp = !heardSpeech && chunks >= NO_SPEECH_CHUNKS;
            if (finished || gaveUp) {
                recording = false;
                recognizer.reset();
                return heardSpeech ? toWav(binaryOutputStream.toByteArray(), filePath) : null;
            }
        } catch (Exception e) {
            logger.error("Error in processing the pcm on listener {}", e.getMessage());
        }
        return null;
    }

    private static double rms(byte[] pcm) {
        double sum = 0;
        int n = pcm.length / 2;
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            short s = (short) ((pcm[i] & 0xff) | (pcm[i + 1] << 8));
            sum += (double) s * s;
        }
        return n == 0 ? 0 : Math.sqrt(sum / n);
    }

    private Path toWav(byte[] pcm, String filePath) {
        Path wav = Path.of(filePath);
        try {
            Files.createDirectories(wav.getParent());
            try (AudioInputStream in = new AudioInputStream(
                    new ByteArrayInputStream(pcm), AUDIO_FORMAT, pcm.length / AUDIO_FORMAT.getFrameSize())) {
                AudioSystem.write(in, AudioFileFormat.Type.WAVE, wav.toFile());
            }
            return wav;
        } catch (Exception e) {
            logger.error("Error in converting the pcm to wav {}", e.getMessage());
            return null;
        }
    }

    public void close() {
        recognizer.close();
    }

}
