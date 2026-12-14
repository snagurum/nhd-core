package com.nhd.batch;

import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.LoadBspTicker;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.BspPlaywrightClient;
import com.nhd.service.loader.BspService;
import com.nhd.service.loader.StockDateProjection;
import com.nhd.service.loader.StockService;
import com.nhd.util.JobName;
import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class BspRunnerPlaywright {
    private static final CsvMapper CSV_MAPPER = new CsvMapper();
    private static final CsvSchema CSV_SCHEMA = CsvSchema.emptySchema().withHeader();
    private static final DateTimeFormatter PRICE_DATE = DateTimeFormatter.ofPattern("dd-MMM-uuuu", Locale.ENGLISH);

    private final BspService bspService;
    private final StockService stockService;
    private final AuditService auditService;
    private final BspPlaywrightClient bspPlaywrightClient;

    @Value("${loader.bsp_playwright.stocks_per_run}")
    private int noOfStocksPerRun;

    @Value("${bsp.historical.download.series:EQ}")
    private String configuredSeries;

    @Scheduled(cron = "${loader.bsp_playwright.scheduler.cron}", zone = "Asia/Kolkata")
    public void runJob() {
        runJob(noOfStocksPerRun);
    }

    public void runJob(int stocksPerRun) {
        runJob(stocksPerRun, null);
    }

    public void runJob(Integer stocksPerRun, String tickerPattern) {
        int limit = stocksPerRun == null ? noOfStocksPerRun : stocksPerRun;
        long startedAt = System.nanoTime();
        log.info("Playwright BSP job started (stock limit {}, ticker pattern {})", limit, tickerPattern);
        try {
            loadPendingStocks(limit, tickerPattern);
        } finally {
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            log.info("Playwright BSP job ended (elapsed {} ms)", elapsedMillis);
        }
    }

    private void loadPendingStocks(int stocksPerRun, String tickerPattern) {
        List<StockDateProjection> pending = tickerPattern == null
            ? bspService.getBspLoadPendingStockDatesWithLimit(stocksPerRun)
            : bspService.getBspLoadPendingStockDatesWithLimit(stocksPerRun, tickerPattern);
        if (pending.isEmpty()) {
            log.info("No pending BSP stocks for the Playwright job");
            return;
        }

        JobStatus batch = auditService.startJobWithComment(JobName.BSP_TICKER, "Playwright");
        int loaded = 0;
        for (StockDateProjection stock : pending) {
            String ticker = stock.getTicker();
            JobStatus unit = null;
            try {
                unit = auditService.startJobWithComment(JobName.BSP_TICKER_UNIT, ticker);
                List<LoadBspTicker> rows = runJobPlaywright(stock);
                bspService.saveAllLoadBspTickers(rows);
                stockService.markBspLoadAttempt(ticker, LocalDate.now());
                auditService.endJobWithSuccessFailureCount(unit, rows.size(), 0);
                loaded++;
            } catch (IOException | InterruptedException | RuntimeException e) {
                log.error("Playwright BSP load stopped at {}", ticker, e);
                try {
                    if (unit != null) {
                        auditService.failJobWithSuccessFailureCount(unit, 0, 1);
                    }
                } finally {
                    try {
                        auditService.failJobWithSuccessFailureCount(batch, loaded, pending.size() - loaded);
                    } finally {
                        if (e instanceof InterruptedException) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
                return;
            }
        }
        auditService.endJobWithSuccessFailureCount(batch, loaded, 0);
    }

    public List<LoadBspTicker> runJobPlaywright(StockDateProjection stockProjection)
        throws IOException, InterruptedException {
        String ticker = stockProjection.getTicker();
        List<String> series = Arrays.stream(configuredSeries.split(","))
            .map(String::strip)
            .map(value -> value.toUpperCase(Locale.ROOT))
            .toList();
        List<LoadBspTicker> rows = new ArrayList<>();

        LocalDate startDate = stockProjection.getLatestDate();
        log.info("Requesting BSP CSVs from nhd-utilities for {} from {}", ticker, startDate);
        List<String> csvFiles = bspPlaywrightClient.fetchCsvFiles(ticker, startDate);
        for (String csv : csvFiles) {
            for (LoadBspTicker row : readCsv(csv, ticker)) {
                if (series.contains(row.getSeries())) {
                    rows.add(row);
                }
            }
        }
        return List.copyOf(rows);
    }

    static List<LoadBspTicker> readCsv(String csv, String ticker) throws IOException {
        String content = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        try (MappingIterator<Map<String, String>> rows =
                 CSV_MAPPER.readerFor(Map.class).with(CSV_SCHEMA).readValues(content)) {
            return rows.readAll().stream().map(row -> mapRow(row, ticker)).toList();
        } catch (IllegalArgumentException | DateTimeException e) {
            throw new IOException("Invalid historical CSV for " + ticker, e);
        }
    }

    private static LoadBspTicker mapRow(Map<String, String> row, String ticker) {
        LoadBspTicker result = new LoadBspTicker();
        result.setTicker(ticker);
        result.setPriceDate(LocalDate.parse(field(row, "DATE"), PRICE_DATE).format(PRICE_DATE));
        result.setSeries(field(row, "SERIES"));
        result.setTradeOpenPrice(number(row, "OPEN"));
        result.setTradeHighPrice(number(row, "HIGH"));
        result.setTradeLowPrice(number(row, "LOW"));
        result.setTradePrevClosePrice(number(row, "PREV. CLOSE"));
        result.setLtp(number(row, "LTP"));
        result.setTradeClosePrice(number(row, "CLOSE"));
        result.setVwap(number(row, "VWAP"));
        result.setHigh52(number(row, "52 WEEK HIGH"));
        result.setLow52(number(row, "52 WEEK LOW"));
        result.setNoOfTradeQty(number(row, "VOLUME"));
        result.setTradeValue(number(row, "VALUE"));
        result.setNoOfTrades(number(row, "NO. OF  TRADES"));
        return result;
    }

    private static String number(Map<String, String> row, String column) {
        String value = field(row, column);
        return value.isEmpty() || "-".equals(value) ? null : value.replace(",", "");
    }

    private static String field(Map<String, String> row, String column) {
        String value = row.get(column);
        if (value == null) {
            throw new IllegalArgumentException("Missing CSV field " + column);
        }
        return value.strip();
    }
}
