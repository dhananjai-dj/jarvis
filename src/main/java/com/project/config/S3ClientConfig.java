package com.project.config;

import com.project.util.Constants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;

@Component
public class S3ClientConfig {
    @Value("${neon.url:}")
    private String url;
    @Value("${neon.region:}")
    private String region;
    @Value("${neon.accessKey:}")
    private String accessKey;
    @Value("${neon.secretKey:}")
    private String secretKey;
    @Value("${neon.bucketName:}")
    private String bucketName;

    private static final String NEON_S3_CONTENT_TYPE = "audio/wav";


    @Bean
    public S3Client getS3Client() {
        return S3Client.builder()
                .endpointOverride(URI.create(url))
                .region(Region.of(region))
                .credentialsProvider(
                        StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }

    @Bean("putObjectRequestBuilder")
    public PutObjectRequest.Builder getPutObjectRequestBuilder() {
        return PutObjectRequest.builder().bucket(bucketName);
    }

}
