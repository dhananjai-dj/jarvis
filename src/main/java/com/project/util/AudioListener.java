package com.project.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.dto.WebSocketData;
import com.project.service.Orchestrator;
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
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class AudioListener {

    private static final Logger logger = LoggerFactory.getLogger(AudioListener.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String WAKE_WORD = "jarvis";
    private static final java.util.List<String> DECOY_WORDS = java.util.List.of(
            // words Jarvis says all the time
            "sir", "service", "services", "serve", "certainly", "certain", "indeed", "very", "well",
            "shall", "would", "could", "require", "required", "request", "assist", "disposal",
            "listening", "pardon", "apologies", "sorry", "understood", "course", "right", "away",
            "moment", "minute", "done", "please", "thank", "thanks", "sure", "okay", "yes", "no",
            "hello", "how", "what", "you", "your", "for", "the", "a", "is", "it", "so", "i", "have",
            "me", "to", "on", "off", "light", "lights", "room", "turn", "time", "today",
            // words that sound close to "jarvis"
            "travis", "harvest", "marvis", "gervais", "davis", "curtis", "charles", "charlotte",
            "carvis", "jarred", "jars", "jar", "surface", "purpose", "nervous", "mars", "charge"
    );

    private static final String GRAMMAR = buildGrammar();

    private static String buildGrammar() {
        java.util.List<String> words = new java.util.ArrayList<>();
        words.add(WAKE_WORD);
        words.addAll(DECOY_WORDS);
        words.add("[unk]");
        return words.stream()
                .map(w -> "\"" + w + "\"")
                .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
    }

    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private static final int PRE_ROLL_MAX_BYTES = 48_000; // 1.5 s of 16kHz/16-bit mono
    private static final boolean INCLUDE_PRE_ROLL = true; // true = recording includes audio just before the wake word
    // Speech detection: threshold = max(MIN_SPEECH_RMS, noiseFloor * NOISE_MULTIPLIER)
    private static final double MIN_SPEECH_RMS = 500.0;
    private static final double NOISE_MULTIPLIER = 1.5;

    private static final long SILENCE_TIMEOUT_MS = 2000L;
    private static final long NO_SPEECH_TIMEOUT_MS = 5000L;
    private static final long MAX_UTTERANCE_MS = 15000L;

    private final Orchestrator orchestrator;
    private final Recognizer recognizer;
    private final LinkedBlockingDeque<WebSocketData> queue = new LinkedBlockingDeque<>(400);

    private final ExecutorService queueProcessingThread = Executors.newSingleThreadExecutor();
    private final ExecutorService fileWriterThread = Executors.newSingleThreadExecutor();
    private final ExecutorService orchestratorThread = Executors.newSingleThreadExecutor();

    private final AtomicBoolean isRecording = new AtomicBoolean();
    private final AtomicBoolean isRunning = new AtomicBoolean(true);
    private final AtomicInteger count = new AtomicInteger(0);

    private final LinkedList<byte[]> preRollBuffer = new LinkedList<>();
    private int preRollBytes = 0;
    private long recordingStartMs = 0L;
    private long lastSpeechMs = 0L;
    private boolean heardSpeech = false;
    private boolean loggedFirstChunk = false;
    private double noiseFloor = 0.0;
    private String lastLoggedText = "";

    public AudioListener(Model model, Orchestrator orchestrator) {
        this.recognizer = new Recognizer(model, 16000f, GRAMMAR);
        this.orchestrator = orchestrator;
        init();
    }

    public void init() {
        logger.info("AudioListener queue processor started");
        queueProcessingThread.submit(this::processQueueData);
    }

    public void feed(WebSocketData webSocketData) {
        try {
            if (webSocketData == null || webSocketData.isMalformed()) {
                return;
            }
            if (!queue.offerLast(webSocketData)) {
                queue.pollFirst();
                if (!queue.offerLast(webSocketData)) {
                    logger.warn("Dropping WebSocket audio chunk for session {} because queue is full",
                            webSocketData.sessionId());
                }
            }
        } catch (Exception e) {
            logger.error("Error in processing Websocket data {}", e.getMessage(), e);
        }
    }

    public void close() {
        isRecording.set(false);
        isRunning.set(false);
        queueProcessingThread.shutdownNow();
        fileWriterThread.shutdown();
        orchestratorThread.shutdown();
        try {
            boolean closed = queueProcessingThread.awaitTermination(2, TimeUnit.SECONDS);
            logger.info("Status of closing processing queue is {}", closed);
            fileWriterThread.awaitTermination(2, TimeUnit.SECONDS);
            orchestratorThread.awaitTermination(2, TimeUnit.SECONDS);
            recognizer.close();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void processQueueData() {
        try {
            LinkedList<byte[]> bytesList = new LinkedList<>();
            while (isRunning.get() || !queue.isEmpty()) {
                WebSocketData webSocketData = queue.poll(100, TimeUnit.MILLISECONDS);
                if (webSocketData == null || webSocketData.isMalformed()) {
                    continue;
                }
                byte[] pcm = webSocketData.pcm();

                if (!loggedFirstChunk) {
                    loggedFirstChunk = true;
                    logger.info("First audio chunk: {} bytes (expected ~3200 for 100ms of 16kHz/16-bit mono)",
                            pcm.length);
                }

                if (!isRecording.get()) {
                    updateNoiseFloor(rootMeanSquare(pcm));
                    appendPreRoll(pcm);
                    if (!isWakeUpWordDetected(pcm)) {
                        continue;
                    }
                    if (INCLUDE_PRE_ROLL) {
                        flushPreRollInfo(bytesList);
                    } else {
                        clearPreRoll();
                    }
                    recordingStartMs = webSocketData.timeStamp();
                    lastSpeechMs = webSocketData.timeStamp();
                    // With pre-roll, the buffer already holds speech ("Good morning Jarvis"),
                    // so use the shorter silence timeout instead of waiting for new speech.
                    // Without pre-roll, the wake word itself must not count as the user's query.
                    heardSpeech = INCLUDE_PRE_ROLL;
                    logger.info("Recording started, noiseFloor={} threshold={}",
                            Math.round(noiseFloor), Math.round(speechThreshold()));
                    continue;
                }

                bytesList.add(pcm);

                if (isUserQueryCompleted(pcm, webSocketData.timeStamp())) {
                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    bytesList.forEach(outputStream::writeBytes);
                    byte[] clone = outputStream.toByteArray();
                    String sessionId = webSocketData.sessionId();
                    fileWriterThread.submit(() -> fileHandler(clone, sessionId));
                    reset(bytesList);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.info("Queue processor interrupted, shutting down");
        } catch (Exception e) {
            logger.error("Error in processing the queue Data {}", e.getMessage(), e);
        }
    }

    private boolean isWakeUpWordDetected(byte[] pcm) {
        try {
            String json = recognizer.acceptWaveForm(pcm, pcm.length)
                    ? recognizer.getResult()
                    : recognizer.getPartialResult();

            String text = extractText(json);
            if (!text.isBlank() && !text.equals(lastLoggedText)) {
                lastLoggedText = text;
            }

            for (String word : text.split("\\s+")) {
                if (WAKE_WORD.equals(word)) {
                    logger.info("Wake word detected");
                    lastLoggedText = "";
                    isRecording.set(true);
                    return true;
                }
            }
        } catch (Exception e) {
            logger.error("Error in identifying wakeup word {}", e.getMessage(), e);
        }
        return false;
    }

    private String extractText(String json) {
        if (json == null || json.isBlank()) {
            return "";
        }
        try {
            JsonNode node = MAPPER.readTree(json);
            String text = node.path("text").asText("");
            if (text.isEmpty()) {
                text = node.path("partial").asText("");
            }
            return text.trim();
        } catch (IOException e) {
            logger.warn("Could not parse Vosk json: {}", json);
            return "";
        }
    }

    /**
     * Tracks the ambient noise level while idle. Chunks much louder than the current
     * floor (someone talking) barely move it; a genuinely louder room slowly raises it.
     */
    private void updateNoiseFloor(double rms) {
        if (noiseFloor == 0.0) {
            noiseFloor = rms;
        } else if (rms < noiseFloor * 1.5) {
            noiseFloor = 0.98 * noiseFloor + 0.02 * rms;
        } else {
            noiseFloor += (rms - noiseFloor) * 0.002;
        }
    }

    private double speechThreshold() {
        return Math.max(MIN_SPEECH_RMS, noiseFloor * NOISE_MULTIPLIER);
    }

    private boolean isUserQueryCompleted(byte[] pcm, long timestampMs) {
        try {
            double rms = rootMeanSquare(pcm);
            double threshold = speechThreshold();
            long elapsed = timestampMs - recordingStartMs;

            logger.debug("rms={} threshold={} heardSpeech={} elapsed={}ms",
                    Math.round(rms), Math.round(threshold), heardSpeech, elapsed);

            if (elapsed >= MAX_UTTERANCE_MS) {   // hard cap first, regardless of loudness
                return true;
            }
            if (rms >= threshold) {
                heardSpeech = true;
                lastSpeechMs = timestampMs;
                return false;
            }
            if (!heardSpeech) {
                return elapsed >= NO_SPEECH_TIMEOUT_MS;
            }
            return (timestampMs - lastSpeechMs) >= SILENCE_TIMEOUT_MS;
        } catch (Exception e) {
            logger.error("Error in finding whether the user query is completed or not", e);
            return false;
        }
    }

    private void appendPreRoll(byte[] pcm) {
        preRollBuffer.addLast(pcm);
        preRollBytes += pcm.length;
        while (preRollBytes > PRE_ROLL_MAX_BYTES && !preRollBuffer.isEmpty()) {
            byte[] evicted = preRollBuffer.removeFirst();
            preRollBytes -= evicted.length;
        }
    }

    private void flushPreRollInfo(LinkedList<byte[]> bytesList) {
        bytesList.addAll(preRollBuffer);
        clearPreRoll();
    }

    private void clearPreRoll() {
        preRollBuffer.clear();
        preRollBytes = 0;
    }

    private double rootMeanSquare(byte[] pcm) {
        try {
            if (pcm == null || pcm.length < 2) {
                return 0.0;
            }
            ShortBuffer shorts = ByteBuffer.wrap(pcm, 0, pcm.length - (pcm.length % 2))
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer();
            int sampleCount = shorts.remaining();
            if (sampleCount == 0) {
                return 0.0;
            }
            double sumSquares = 0.0;
            while (shorts.hasRemaining()) {
                short sample = shorts.get();
                sumSquares += (double) sample * sample;
            }
            return Math.sqrt(sumSquares / sampleCount);
        } catch (Exception e) {
            logger.warn("Error in processing root mean square {}", e.getMessage(), e);
        }
        return 0.0;
    }

    private void reset(LinkedList<byte[]> bytesList) {
        bytesList.clear();
        clearPreRoll();
        isRecording.set(false);
        heardSpeech = false;
        recordingStartMs = 0L;
        lastSpeechMs = 0L;
        lastLoggedText = "";
        try {
            recognizer.reset();
        } catch (Exception e) {
            logger.error("Error resetting Vosk recognizer", e);
        }
    }

    private void fileHandler(byte[] pcm, String sessionId) {
        int index = count.incrementAndGet();
        String filePath = Constants.RECORDING_PATH_PREFIX + sessionId + "/" + index + "/"
                + Constants.INPUT_RECORDING_FILE_NAME;
        Path wav = Path.of(filePath);
        try {
            if (wav.getParent() != null) {
                Files.createDirectories(wav.getParent());
            }
            try (AudioInputStream in = new AudioInputStream(
                    new ByteArrayInputStream(pcm),
                    AUDIO_FORMAT,
                    pcm.length / AUDIO_FORMAT.getFrameSize())) {
                AudioSystem.write(in, AudioFileFormat.Type.WAVE, wav.toFile());
            } catch (IOException e) {
                logger.error("Error in writing to wav file {}", e.getMessage(), e);
                return;
            }
            logger.info("Saved utterance to {} ({} bytes)", wav, pcm.length);
            orchestratorThread.submit(() ->
                    orchestrator.respond(wav.toFile(), sessionId, wav.getParent().toString(), false)
            );
        } catch (Exception e) {
            logger.error("Error converting PCM to WAV", e);
        }
    }
}