package com.nhd.batch;

import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.LoadTicker;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.StockService;
import com.nhd.service.loader.CrawlerUtilitiesClient;
import com.nhd.util.JobName;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class TickerRunner {
    private final StockService stockService;
    private final AuditService auditService;
    private final CrawlerUtilitiesClient crawlerUtilitiesClient;

    @Scheduled(cron = "${loader.ticker.scheduler.cron}")
    public void runJob() {
        if (stockService.isTodayAHoliday()) {
            log.info("Today {} is a holiday", stockService.findByHolidayDate(LocalDate.now()));
            return;
        }

        JobStatus audit = auditService.startJob(JobName.TICKER);
        try {
            log.info("Requesting ticker list from nhd-utilities");
            List<LoadTicker> tickers = crawlerUtilitiesClient.fetchTickers();
            if (tickers == null || tickers.isEmpty()) {
                throw new IllegalStateException("nhd-utilities returned no tickers");
            }
            stockService.saveAllLoadTickers(tickers);
            log.info("Loaded {} tickers", tickers.size());
            auditService.endJobWithSuccessFailureCount(audit, tickers.size(), 0);
        } catch (RuntimeException e) {
            log.error("Ticker load failed", e);
            auditService.failJobWithSuccessFailureCount(audit, 0, 1);
        }
    }
}
