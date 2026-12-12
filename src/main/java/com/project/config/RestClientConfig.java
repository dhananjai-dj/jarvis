package com.project.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {
    @Value("${jena.baseUrl:}")
    private String jenaBaseUrl;
    @Value("${jena.key:}")
    private String jenaApiKey;

    @Value("${communication.telegram.baseUrl:}")
    private String telegramBaseUrl;
    @Value("${communication.telegram.botToken:}")
    private String telegramBotToken;

    @Bean(name = "jenaRestClient")
    public RestClient getJenaRestClient() {
        return RestClient.builder().baseUrl(jenaBaseUrl).defaultHeader("Authorization", "Bearer " + jenaApiKey).build();
    }

    @Bean(name = "telegramRestClient")
    public RestClient getTelegramRestClient() {
        SimpleClientHttpRequestFactory simpleClientHttpRequestFactory = new SimpleClientHttpRequestFactory();
        simpleClientHttpRequestFactory.setConnectTimeout(5_000);
        simpleClientHttpRequestFactory.setReadTimeout(40_000);
        return RestClient.builder().baseUrl(telegramBaseUrl + telegramBotToken + "/").defaultHeader("Content-Type", "application/json").requestFactory(simpleClientHttpRequestFactory).build();
    }

}
