package com.project.service;

import com.project.dto.requests.RAGRequest;
import com.project.dto.requests.SearchRequestInternal;
import com.project.util.EmbeddingUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class RAGService {

    private static final Logger logger = LoggerFactory.getLogger(RAGService.class);
    private final ExecutorService uploadExecutor = Executors.newFixedThreadPool(4);


    private final VectorStore vectorStore;
    private final ObjectMapper objectMapper;

    public RAGService(VectorStore vectorStore, ObjectMapper objectMapper) {
        this.vectorStore = vectorStore;
        this.objectMapper = objectMapper;
    }


    public void uploadFile(RAGRequest ragRequest) {
        try {
            if (ragRequest.file() == null) {
                pushData(ragRequest.content(), ragRequest.metaData());
                return;
            }
            MultipartFile file = ragRequest.file();
            Map<String, Object> metaData = ragRequest.metaData();
            byte[] bytes = file.getBytes();
            String fileName = file.getOriginalFilename();
            uploadExecutor.submit(() -> {
                List<Document> documents = EmbeddingUtils.extractStringFromFile(fileName, bytes, metaData);
                if (!documents.isEmpty()) {
                    uploadDocuments(documents);
                }
            });
        } catch (Exception e) {
            logger.error("Error in uploading file to Qdrat {}", e.getMessage());
        }
    }


    private void pushData(String data, Map<String, Object> metaData) {
        try {
            Document document = new Document(data, metaData);
            uploadDocuments(List.of(document));
        } catch (Exception e) {
            logger.error("Error in processing document {}", e.getMessage());
        }
    }

    private void uploadDocuments(List<Document> documentList) {
        try {
            vectorStore.add(documentList);
            logger.info("Data pushed to qdrant!!!");
        } catch (Exception e) {
            logger.error("Error in uploading Documents to Qdrant {}", e.getMessage());
        }
    }

    public List<Map<String, Object>> searchKnowledgeBase(SearchRequestInternal searchRequestInternal) {
        SearchRequest searchRequest = searchRequestInternal.getSearchRequest();
        List<Document> similarDocuments = vectorStore.similaritySearch(searchRequest);
        List<Map<String, Object>> results = new ArrayList<>();
        for (Document document : similarDocuments) {
            results.add(Map.of(
                    "content", Objects.toString(document.getText(), ""),
                    "metadata", document.getMetadata()));
        }
        return results;
    }

    public String searchKnowledgeBase(String toolInput) {
        try {
            SearchRequest searchRequest = objectMapper
                    .readValue(toolInput, SearchRequestInternal.class)
                    .getSearchRequest();
            logger.info("Search Request values {}", searchRequest.toString());
            List<Document> similarDocuments = vectorStore.similaritySearch(searchRequest);
            List<Map<String, Object>> results = new ArrayList<>();
            for (Document document : similarDocuments) {
                results.add(Map.of(
                        "content", Objects.toString(document.getText(), ""),
                        "metadata", document.getMetadata()));
            }
            logger.info("Response from tool {}", results);
            return objectMapper.writeValueAsString(Map.of("results", results));
        } catch (Exception e) {
            logger.error("Error in fetching data from Vector DataBase", e);
            return "{\"error\":\"knowledge base search failed\"}";
        }
    }

}
