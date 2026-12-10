package com.nhd.batch;

import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.LoadTicker;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.StockService;
import com.nhd.service.loader.CrawlerUtilitiesClient;
import com.nhd.util.JobName;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TickerRunnerTest {
    private final StockService stockService = mock(StockService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final CrawlerUtilitiesClient client = mock(CrawlerUtilitiesClient.class);
    private final TickerRunner runner = new TickerRunner(stockService, auditService, client);

    @Test
    void savesFetchedTickersAndCompletesTheAudit() {
        JobStatus audit = new JobStatus();
        List<LoadTicker> tickers = List.of(new LoadTicker());
        when(auditService.startJob(JobName.TICKER)).thenReturn(audit);
        when(client.fetchTickers()).thenReturn(tickers);

        runner.runJob();

        verify(stockService).saveAllLoadTickers(tickers);
        verify(auditService).endJobWithSuccessFailureCount(audit, 1, 0);
    }

    @Test
    void doesNotReplaceExistingTickersWhenUtilitiesReturnsAnEmptyList() {
        JobStatus audit = new JobStatus();
        when(auditService.startJob(JobName.TICKER)).thenReturn(audit);
        when(client.fetchTickers()).thenReturn(List.of());

        runner.runJob();

        verify(stockService, never()).saveAllLoadTickers(anyList());
        verify(auditService).failJobWithSuccessFailureCount(audit, 0, 1);
    }
}
