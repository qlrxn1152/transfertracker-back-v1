package com.dhoon.transfertracker.external.football.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Slf4j
@Configuration(proxyBeanMethods = false)
public class ApiFootballConfig {

    @Bean("footballRequestFactory")
    public HttpComponentsClientHttpRequestFactory footballRequestFactory(
            @Value("${football.api.http.max-total:25}") int maxTotal,
            @Value("${football.api.http.max-per-route:5}") int maxPerRoute
    ) {

        PoolingHttpClientConnectionManager connectionManager =
                PoolingHttpClientConnectionManagerBuilder.create()
                        .useSystemProperties()
                        .setMaxConnTotal(maxTotal)
                        .setMaxConnPerRoute(maxPerRoute)
                        .build();

        log.info(
                "[FOOTBALL HTTP CONNECTION POOL] MaxTotal: {}, MaxPerRoute: {}",
                connectionManager.getMaxTotal(),
                connectionManager.getDefaultMaxPerRoute()
        );

        return new HttpComponentsClientHttpRequestFactory(
                HttpClients.custom()
                        .useSystemProperties()
                        .setConnectionManager(connectionManager)
                        .build()
        );
    }

    @Bean("footballRestClient")
    public RestClient apiFootballClient(
            RestClient.Builder builder,
            @Qualifier("footballRequestFactory")
            HttpComponentsClientHttpRequestFactory requestFactory,
            @Value("${football.api.base-url}") String baseUrl,
            @Value("${football.api.key}") String apiKey
    ) {

        return builder
                .requestFactory(requestFactory)
                .baseUrl(baseUrl)
                .defaultHeader("x-apisports-key", apiKey)
                .build();
    }
}