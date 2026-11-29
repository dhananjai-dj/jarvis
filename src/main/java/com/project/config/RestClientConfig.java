package com.project.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {
    @Value("${jena.baseUrl:}")
    private String jenaBaseUrl;
    @Value("${jena.key:}")
    private String jenaApiKey;

    @Bean(name = "jenaRestClient")
    public RestClient getJenaRestClient() {
        return RestClient.builder().baseUrl(jenaBaseUrl).defaultHeader("Authorization", "Bearer " + jenaApiKey).build();
    }

}
