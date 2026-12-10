package com.nhd.service.loader;

import com.nhd.models.loader.Holiday;
import com.nhd.models.loader.LoadBspTicker;
import com.nhd.models.loader.LoadTicker;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@Component
public class CrawlerUtilitiesClient {
    private static final ParameterizedTypeReference<List<LoadTicker>> TICKERS = new ParameterizedTypeReference<>() {};

    private static final ParameterizedTypeReference<List<Holiday>> HOLIDAYS = new ParameterizedTypeReference<>() {};

    private static final ParameterizedTypeReference<List<LoadBspTicker>> BSP_ROWS = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final RestClient historicalClient;

    public CrawlerUtilitiesClient(
        RestClient.Builder builder,
        @Value("${app.utilities.url}") String utilitiesUrl,
        @Value("${loader.bsp_ticker.request_timeout:15m}") Duration historicalTimeout
    ) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        restClient = builder.baseUrl(utilitiesUrl).requestFactory(requestFactory).build();
        JdkClientHttpRequestFactory historicalFactory = new JdkClientHttpRequestFactory(httpClient);
        historicalFactory.setReadTimeout(historicalTimeout);
        historicalClient = restClient.mutate().requestFactory(historicalFactory).build();
    }

    public List<LoadTicker> fetchTickers() {
        return restClient.get().uri("/crawler/tickers").retrieve().body(TICKERS);
    }

    public List<Holiday> fetchHolidays() {
        return restClient.get().uri("/crawler/holidays").retrieve().body(HOLIDAYS);
    }

    public String fetchDspDetails(String ticker) {
        String details = restClient.get().uri("/crawler/dsp?ticker={ticker}", ticker).retrieve().body(String.class);
        if (details == null || details.isBlank()) {
            throw new IllegalStateException("nhd-utilities returned no DSP quote for " + ticker);
        }
        return details;
    }

    public List<LoadBspTicker> fetchBspHistory(String ticker, String series, LocalDate startDate) {
        List<LoadBspTicker> rows = historicalClient.get()
            .uri("/crawler/bsp?ticker={ticker}&series={series}&startDate={startDate}", ticker, series, startDate)
            .retrieve().body(BSP_ROWS);
        if (rows == null) {
            throw new IllegalStateException("nhd-utilities did not return BSP history for " + ticker);
        }
        return rows;
    }
}
