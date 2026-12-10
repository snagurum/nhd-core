package com.nhd.batch;

import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.LoadBspTicker;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.BspPlaywrightClient;
import com.nhd.service.loader.BspService;
import com.nhd.service.loader.StockDateProjection;
import com.nhd.service.loader.StockService;
import com.nhd.util.JobName;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BspRunnerPlaywrightTest {
    @Test
    void mapsNseHistoricalCsvToLoaderFields() throws IOException {
        String csv = """
            DATE,SERIES,OPEN,HIGH,LOW,PREV. CLOSE,LTP,CLOSE,VWAP,52 WEEK HIGH,52 WEEK LOW,VOLUME,VALUE,NO. OF  TRADES
            03-Dec-2026,EQ,"1,164.00","1,173.00","1,146.80","1,156.00","1,151.70","1,151.80","1,155.81","1,728.00","980.40","71,94,576","8,31,55,37,735.10","93,995"
            """;

        LoadBspTicker expected = new LoadBspTicker();
        expected.setTicker("INFY");
        expected.setPriceDate("03-Dec-2026");
        expected.setSeries("EQ");
        expected.setTradeOpenPrice("1164.00");
        expected.setTradeHighPrice("1173.00");
        expected.setTradeLowPrice("1146.80");
        expected.setTradePrevClosePrice("1156.00");
        expected.setLtp("1151.70");
        expected.setTradeClosePrice("1151.80");
        expected.setVwap("1155.81");
        expected.setHigh52("1728.00");
        expected.setLow52("980.40");
        expected.setNoOfTradeQty("7194576");
        expected.setTradeValue("8315537735.10");
        expected.setNoOfTrades("93995");

        assertThat(BspRunnerPlaywright.readCsv(csv, "INFY")).containsExactly(expected);
        assertThat(BspRunnerPlaywright.readCsv("\uFEFF" + csv, "INFY")).containsExactly(expected);
    }

    @Test
    void usesTheConfiguredStockLimitAndStopsAfterTheFirstError() throws IOException, InterruptedException {
        BspService bspService = mock(BspService.class);
        StockService stockService = mock(StockService.class);
        AuditService auditService = mock(AuditService.class);
        BspRunnerPlaywright runner = spy(new BspRunnerPlaywright(bspService, stockService, auditService, mock(BspPlaywrightClient.class)));
        ReflectionTestUtils.setField(runner, "noOfStocksPerRun", 2);

        StockDateProjection first = mock(StockDateProjection.class);
        StockDateProjection second = mock(StockDateProjection.class);
        JobStatus batch = new JobStatus();
        JobStatus unit = new JobStatus();
        when(first.getTicker()).thenReturn("INFY");
        when(bspService.getBspLoadPendingStockDatesWithLimit(2)).thenReturn(List.of(first, second));
        when(auditService.startJobWithComment(JobName.BSP_TICKER, "Playwright")).thenReturn(batch);
        when(auditService.startJobWithComment(JobName.BSP_TICKER_UNIT, "INFY")).thenReturn(unit);
        doThrow(new IOException("CSV download failed")).when(runner).runJobPlaywright(first);

        runner.runJob();

        verify(runner, never()).runJobPlaywright(second);
        verifyNoInteractions(stockService);
        verify(auditService).failJobWithSuccessFailureCount(unit, 0, 1);
        verify(auditService).failJobWithSuccessFailureCount(batch, 0, 2);
    }

    @Test
    void usesTheRequestedStockLimitWhenTheJobIsTriggeredManually() {
        BspService bspService = mock(BspService.class);
        BspRunnerPlaywright runner = new BspRunnerPlaywright(
            bspService, mock(StockService.class), mock(AuditService.class), mock(BspPlaywrightClient.class));
        ReflectionTestUtils.setField(runner, "noOfStocksPerRun", 100);
        when(bspService.getBspLoadPendingStockDatesWithLimit(3)).thenReturn(List.of());

        runner.runJob(3);

        verify(bspService).getBspLoadPendingStockDatesWithLimit(3);
        verify(bspService, never()).getBspLoadPendingStockDatesWithLimit(100);
    }

    @Test
    void keepsMultipleConfiguredSeriesForTheSameDate() throws IOException, InterruptedException {
        BspPlaywrightClient playwright = mock(BspPlaywrightClient.class);
        BspRunnerPlaywright runner = new BspRunnerPlaywright(
            mock(BspService.class), mock(StockService.class), mock(AuditService.class), playwright);
        ReflectionTestUtils.setField(runner, "configuredSeries", "EQ,BL");
        StockDateProjection stock = mock(StockDateProjection.class);
        when(stock.getTicker()).thenReturn("INFY");
        LocalDate startDate = LocalDate.of(2026, 12, 1);
        when(stock.getLatestDate()).thenReturn(startDate);
        when(playwright.fetchCsvFiles("INFY", startDate)).thenReturn(List.of("""
            DATE,SERIES,OPEN,HIGH,LOW,PREV. CLOSE,LTP,CLOSE,VWAP,52 WEEK HIGH,52 WEEK LOW,VOLUME,VALUE,NO. OF  TRADES
            03-Dec-2026,EQ,100,101,98,102,100,100,100,120,80,10,1000,3
            03-Dec-2026,BL,99,99,99,100,99,99,99,120,80,5,495,1
            03-Dec-2026,BE,98,98,98,99,98,98,98,120,80,2,196,1
            """));

        assertThat(runner.runJobPlaywright(stock))
            .extracting(LoadBspTicker::getSeries)
            .containsExactly("EQ", "BL");
    }
}
