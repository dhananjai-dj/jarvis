package com.project.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
public class S3Service {

    private static final Logger logger = LoggerFactory.getLogger(S3Service.class);

    private final S3Client s3Client;
    private final PutObjectRequest.Builder putObjectRequestBuilder;

    public S3Service(S3Client s3Client, @Qualifier("putObjectRequestBuilder") PutObjectRequest.Builder putObjectRequestBuilder) {
        this.s3Client = s3Client;
        this.putObjectRequestBuilder = putObjectRequestBuilder;
    }

    public void uploadFile(String key, String contentType, byte[] bytes) {
        try {
            logger.info("Starting to upload");
            PutObjectRequest request = putObjectRequestBuilder.key(key).contentType(contentType).build();
            s3Client.putObject(request, RequestBody.fromBytes(bytes));
            logger.info("Upload complete");
        } catch (Exception e) {
            logger.error("Error in uploading file to s3 {}", e.getMessage());
        }

    }
}
