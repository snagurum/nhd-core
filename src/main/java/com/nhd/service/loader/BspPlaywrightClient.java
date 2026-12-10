package com.nhd.service.loader;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@Component
public class BspPlaywrightClient {
    private static final ParameterizedTypeReference<List<String>> CSV_FILES = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public BspPlaywrightClient(
        RestClient.Builder builder,
        @Value("${app.utilities.url}") String utilitiesUrl,
        @Value("${loader.bsp_playwright.request_timeout}") Duration requestTimeout
    ) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(requestTimeout);
        restClient = builder.baseUrl(utilitiesUrl).requestFactory(requestFactory).build();
    }

    public List<String> fetchCsvFiles(String ticker, LocalDate startDate) throws IOException {
        List<String> files = restClient.get()
            .uri("/playwright/bspRunner?ticker={ticker}&startDate={startDate}", ticker, startDate)
            .retrieve()
            .body(CSV_FILES);
        if (files == null) {
            throw new IOException("Empty response from nhd-utilities for " + ticker);
        }
        return files;
    }
}
