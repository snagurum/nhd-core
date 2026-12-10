package com.nhd.batch;

import com.nhd.models.loader.Holiday;
import com.nhd.models.loader.JobStatus;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.CrawlerUtilitiesClient;
import com.nhd.service.loader.StockService;
import com.nhd.util.JobName;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class HolidayRunner {
    private final AuditService auditService;
    private final StockService stockService;
    private final CrawlerUtilitiesClient crawlerUtilitiesClient;

    @Scheduled(cron = "${loader.holiday.scheduler.cron}")
    public void runJob() {
        JobStatus audit = auditService.startJob(JobName.HOLIDAY);
        try {
            List<Holiday> holidays = crawlerUtilitiesClient.fetchHolidays();
            if (holidays == null) {
                throw new IllegalStateException("nhd-utilities did not return a holiday list");
            }
            stockService.saveAllHolidays(holidays);
            auditService.endJob(audit);
        } catch (RuntimeException e) {
            log.error("Holiday load failed", e);
            auditService.failJob(audit);
        }
    }
}
