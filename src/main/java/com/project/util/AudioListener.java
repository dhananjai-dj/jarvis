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
    private static final double SPEECH_RMS = 1500.0;
    private static final long SILENCE_MS = 5_000L;
    private static final long NO_SPEECH_MS = 5_000L;
    private static final long MAX_RECORDING_MS = 20_000L;
    private static final long WAKE_WORD_COOLDOWN_MS = 2_000L;

    private static final Logger logger = LoggerFactory.getLogger(AudioListener.class);
    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private static final double BYTES_PER_MS =
            (AUDIO_FORMAT.getSampleRate() * AUDIO_FORMAT.getFrameSize()) / 1000.0; // 32.0 bytes/ms

    private final Recognizer recognizer;
    private final ByteArrayOutputStream binaryOutputStream = new ByteArrayOutputStream();

    private boolean recording;
    private boolean heardSpeech;
    private boolean hasCarryByte;
    private byte carryByte;
    private long streamElapsedMs;
    private long recordingStartStreamMs;
    private long lastSpeechStreamMs;
    private long cooldownUntilStreamMs;

    public AudioListener(Model model) {
        this.recognizer = new Recognizer(model, 16000f, "[\"" + WAKE_WORD + "\", \"[unk]\"]");
    }

    public Path feed(byte[] pcm, String filePath) {
        if (pcm == null || pcm.length == 0) {
            return null;
        }

        try {
            byte[] aligned = alignToSampleBoundary(pcm);
            if (aligned.length == 0) {
                return null;
            }

            long chunkMs = Math.max(1L, Math.round(aligned.length / BYTES_PER_MS));
            streamElapsedMs += chunkMs;

            if (!recording) {
                if (streamElapsedMs < cooldownUntilStreamMs) {
                    return null;
                }

                String json = recognizer.acceptWaveForm(aligned, aligned.length)
                        ? recognizer.getResult()
                        : recognizer.getPartialResult();
                if (!json.contains("\"" + WAKE_WORD + "\"")) {
                    return null;
                }

                recognizer.reset();
                recording = true;
                heardSpeech = false;
                recordingStartStreamMs = streamElapsedMs;
                lastSpeechStreamMs = streamElapsedMs;
                binaryOutputStream.reset();
                logger.info("Wakeup word detected on the sentence {}", json);
            }

            binaryOutputStream.write(aligned);

            double currentRms = rms(aligned);
            if (currentRms > SPEECH_RMS) {
                heardSpeech = true;
                lastSpeechStreamMs = streamElapsedMs;
            }

            long sinceLastSpeechMs = streamElapsedMs - lastSpeechStreamMs;
            long sinceStartMs = streamElapsedMs - recordingStartStreamMs;

            boolean silentAfterSpeech = heardSpeech && sinceLastSpeechMs >= SILENCE_MS;
            boolean noSpeechAfterWakeWord = !heardSpeech && sinceStartMs >= NO_SPEECH_MS;
            boolean maxReached = sinceStartMs >= MAX_RECORDING_MS;

            if (silentAfterSpeech || noSpeechAfterWakeWord || maxReached) {
                recording = false;
                cooldownUntilStreamMs = streamElapsedMs + WAKE_WORD_COOLDOWN_MS;
                recognizer.reset();
                byte[] captured = binaryOutputStream.toByteArray();
                binaryOutputStream.reset();
                return toWav(captured, filePath);
            }
        } catch (Exception e) {
            logger.error("Error in processing the pcm on listener {}", e.getMessage());
        }
        return null;
    }

    private byte[] alignToSampleBoundary(byte[] input) {
        int totalLen = input.length + (hasCarryByte ? 1 : 0);
        int usableLen = (totalLen / 2) * 2;
        boolean nextHasCarry = (totalLen % 2) != 0;
        byte nextCarry = nextHasCarry ? input[input.length - 1] : 0;

        if (usableLen == 0) {
            hasCarryByte = nextHasCarry;
            carryByte = nextCarry;
            return new byte[0];
        }

        byte[] out = new byte[usableLen];
        int outIdx = 0;
        int inIdx = 0;

        if (hasCarryByte) {
            out[outIdx++] = carryByte;
        }
        int copyFromInput = usableLen - outIdx;
        System.arraycopy(input, inIdx, out, outIdx, copyFromInput);

        hasCarryByte = nextHasCarry;
        carryByte = nextCarry;
        return out;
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
        if (pcm == null || pcm.length == 0) {
            return null;
        }
        Path wav = Path.of(filePath);
        try {
            if (wav.getParent() != null) {
                Files.createDirectories(wav.getParent());
            }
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