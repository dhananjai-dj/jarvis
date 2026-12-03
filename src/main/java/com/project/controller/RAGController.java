package com.project.controller;

import com.project.dto.requests.RAGRequest;
import com.project.dto.requests.SearchRequestInternal;
import com.project.service.RAGService;
import com.project.util.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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
    public List<Map<String, Object>> search(@RequestBody SearchRequestInternal ragRequest){
        return rag.searchKnowledgeBase(ragRequest);
    }
}
