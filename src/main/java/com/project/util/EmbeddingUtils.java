package com.project.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EmbeddingUtils {

    private static final Set<String> validExtensions = Set.of(".md", ".txt", ".pdf", ".doc", ".ppt");
    private static final Pattern HEADER = Pattern.compile("(?m)^## \\[(.+?)\\] (.+)$");
    private static final Pattern META = Pattern.compile("(?m)^meta: (.+)$");
    private static final Logger logger = LoggerFactory.getLogger(EmbeddingUtils.class);

    public static List<Document> extractStringFromFile(String fileName, byte[] bytes, Map<String, Object> metaData) {
        try {
            String extension = getFileExtension(fileName);
            if (!validExtensions.contains(extension)) {
                logger.info("Not a valid file to upload {}", extension);
                return List.of();
            }
            if (fileName.endsWith(".md") && new String(bytes, StandardCharsets.UTF_8).contains("## [")) {
                return extractKnowledgeBase(bytes, metaData);
            }
            TikaDocumentReader reader = new TikaDocumentReader(new ByteArrayResource(bytes));
            List<Document> rawDocs = reader.get();
            TokenTextSplitter tokenTextSplitter = TokenTextSplitter.builder().build();
            List<Document> chunks = tokenTextSplitter.split(rawDocs);
            for (Document chunk : chunks) {
                chunk.getMetadata().putAll(metaData);
            }
            return chunks;
        } catch (Exception e) {
            logger.error("Error in extracting String from File {}", e.getMessage());
        }
        return List.of();
    }


    private static List<Document> extractKnowledgeBase(byte[] bytes, Map<String, Object> globalMeta) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        List<Document> docs = new ArrayList<>();

        for (String block : text.split("(?m)^---\\s*$")) {
            Matcher h = HEADER.matcher(block);
            Matcher m = META.matcher(block);
            if (!h.find() || !m.find()) continue;       // skips the file intro block

            String chunkId = h.group(1);
            String title = h.group(2);

            Map<String, Object> meta = new HashMap<>();
            meta.put("chunk_id", chunkId);
            meta.put("title", title);
            for (String kv : m.group(1).split("\\s*\\|\\s*")) {
                String[] p = kv.split("=", 2);
                if (p.length == 2) meta.put(p[0].trim(), p[1].trim());
            }
            globalMeta.forEach(meta::putIfAbsent);

            String body = block.substring(m.end()).trim();
            String id = UUID.nameUUIDFromBytes(chunkId.getBytes(StandardCharsets.UTF_8)).toString();

            docs.add(new Document(id, title + ". " + body, meta));
        }
        return docs;
    }

    public static String getFileExtension(String fileName) {
        fileName = Path.of(fileName).getFileName().toString();
        if (StringUtils.isEmpty(fileName)) {
            return "";
        }
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dotIndex);
    }
}
