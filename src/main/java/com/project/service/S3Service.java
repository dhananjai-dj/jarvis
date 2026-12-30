package com.project.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class S3Service {

    private static final Logger logger = LoggerFactory.getLogger(S3Service.class);

    private static final String audioContentType = "audio/wav";
    private final S3Client s3Client;
    private final PutObjectRequest.Builder putObjectRequestBuilder;
    private final ExecutorService uploadExecutor = Executors.newSingleThreadExecutor();


    public S3Service(S3Client s3Client, @Qualifier("putObjectRequestBuilder") PutObjectRequest.Builder putObjectRequestBuilder) {
        this.s3Client = s3Client;
        this.putObjectRequestBuilder = putObjectRequestBuilder;
    }

    public void uploadAudioFile(String key, byte[] bytes) {
        uploadExecutor.submit(() -> {
            try {
                PutObjectRequest request = putObjectRequestBuilder.key(key).contentType(audioContentType).build();
                s3Client.putObject(request, RequestBody.fromBytes(bytes));
            } catch (Exception e) {
                logger.error("Error in uploading file to s3 {}", e.getMessage());
            }
            logger.info("Upload complete for the key {}", key);
        });
    }
}
