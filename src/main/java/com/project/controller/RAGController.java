package com.project.controller;

import com.project.dto.RAGRequest;
import com.project.dto.SearchRequestInternal;
import com.project.service.RAGService;
import com.project.util.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/rag")
public class RAGController {


    private final RAGService rag;
    private final ExecutorService uploadExecutor = Executors.newFixedThreadPool(4);

    public RAGController(RAGService rag) {
        this.rag = rag;
    }

    @PostMapping(value = "/upload-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadToBrain(@ModelAttribute RAGRequest ragRequest) {
        if (ragRequest.file().isEmpty() && StringUtils.isEmpty(ragRequest.content())) {
            return ResponseEntity.noContent().build();
        }
        uploadExecutor.submit(() -> rag.uploadFile(ragRequest));
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/search")
    public Map<String, Object> search(SearchRequestInternal ragRequest){
        return rag.searchKnowledgeBase(ragRequest);
    }
}
