package com.nhd.batch;

import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.LoadBspTicker;
import com.nhd.models.loader.Stock;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.BspService;
import com.nhd.service.loader.CrawlerUtilitiesClient;
import com.nhd.service.loader.StockDateProjection;
import com.nhd.service.loader.StockService;
import com.nhd.util.JobName;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
public class BspRunner {
    private final BspService bspService;

    private final StockService stockService;

    private final AuditService auditService;

    private final Integer stocksPerRun;
    private final CrawlerUtilitiesClient crawlerUtilitiesClient;

    public BspRunner(
        BspService bspService,
        StockService stockService,
        AuditService auditService,
        @Value("${loader.bsp_ticker.stocks_per_run}") Integer stocksPerRun,
        CrawlerUtilitiesClient crawlerUtilitiesClient
    ) {
        this.bspService = bspService;
        this.stockService = stockService;
        this.auditService = auditService;
        this.stocksPerRun = stocksPerRun;
        this.crawlerUtilitiesClient = crawlerUtilitiesClient;
    }

    @Scheduled(cron="${loader.bsp_ticker.scheduler.cron}")
    public void runJob(){
        runJob0(stocksPerRun);
    }

    @Value("${bsp.historical.download.series:EQ}")
    private String bspHistoricalDownloadSeries;

    public void runJob0(Integer paramStocksPerRun){
        Integer stocksPerRun = paramStocksPerRun;
        if(stocksPerRun == null ) stocksPerRun = this.stocksPerRun;
        List<StockDateProjection> remainingStockDateProjections = bspService.getBspLoadPendingStockDatesWithLimit(stocksPerRun);
        if (remainingStockDateProjections.isEmpty()){
            log.info("BSP: No tickers available stopping...");
            return;
        }

        List<String> processedTickers = new ArrayList<>();
        JobStatus audit = auditService.startJob(JobName.BSP_TICKER);

        log.info( "BSP Loader  Start: Total = {},  Retrieved = {}", remainingStockDateProjections.size(), processedTickers.size());

        int count = 0;
        boolean jobFailure = false;
        for (StockDateProjection item : remainingStockDateProjections) {
            JobStatus bspUnit = auditService.startJobWithComment(JobName.BSP_TICKER_UNIT, item.getTicker());
            try{

                List<LoadBspTicker> loadBspTickers = crawlerUtilitiesClient.fetchBspHistory(
                    item.getTicker(), bspHistoricalDownloadSeries, item.getLatestDate());
                persistData(loadBspTickers);
                stockService.markBspLoadAttempt(item.getTicker(), LocalDate.now());
                processedTickers.add(item.getTicker());
                auditService.endJobWithSuccessFailureCount(bspUnit,loadBspTickers.size(),0);
                log.info("bsp ticker loaded for ticker = ( #{}) {}, count = {}, ",(++count),item.getTicker(),loadBspTickers.size());

            } catch (RuntimeException e){
                log.error(e.getMessage(), e);
                auditService.failJobWithSuccessFailureCount(bspUnit, 0, 1);
                jobFailure = true;
                break;
            }
        }
        
        log.info( "BSP Loader End: Total = {},  Retrieved = {}", remainingStockDateProjections.size(), processedTickers.size());
        if(jobFailure)
            auditService.failJobWithSuccessFailureCount(audit,processedTickers.size(),(remainingStockDateProjections.size()-processedTickers.size()));
        else
            auditService.endJobWithSuccessFailureCount(audit,processedTickers.size(),(remainingStockDateProjections.size()-processedTickers.size()));
    }

    public void persistData(List <LoadBspTicker> loadBspTickers, Stock stock){
        bspService.saveAllLoadBspTickers(loadBspTickers);
        stockService.saveStock(stock);
    }

    public void persistData(List <LoadBspTicker> loadBspTickers){
        bspService.saveAllLoadBspTickers(loadBspTickers);
    }

}
