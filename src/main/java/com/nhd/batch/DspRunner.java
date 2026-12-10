package com.nhd.batch;

import com.nhd.config.loader.LoaderCrawlerProperties;
import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.LoadDspTicker;
import com.nhd.models.loader.Stock;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.CrawlerUtilitiesClient;
import com.nhd.service.loader.DspService;
import com.nhd.service.loader.StockService;
import com.nhd.util.JobName;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class DspRunner {
    private final StockService stockService;
    private final DspService dspService;
    private final AuditService auditService;
    private final LoaderCrawlerProperties crawlerProperties;
    private final CrawlerUtilitiesClient crawlerUtilitiesClient;

    @Scheduled(cron="${loader.dsp_ticker.scheduler.cron}")
    public void runJob(){
        if( this.stockService.isTodayAHoliday()){
            log.info("Today {} is a Holday ", this.stockService.findByHolidayDate(LocalDate.now()));
            return;
        }
 
        if (!auditService.getTodaysJobStatusByJobName(String.valueOf(JobName.DSP_TICKER)).isEmpty()) return;        
        long jobStart = System.currentTimeMillis();
        int count = 0;
        
        JobStatus audit = auditService.startJob(JobName.DSP_TICKER);
        log.info("DSP job started: {}", audit);

        List<Stock> stocks = stockService.getActiveTickers();
        Map<String, LoadDspTicker> processed = new HashMap<>();

        for (Stock stock : stocks) {
            long tickerStart = System.currentTimeMillis();

            try {
                LoadDspTicker row = new LoadDspTicker();
                row.setTicker(stock.getTicker());
                row.setCompanyDetails(crawlerUtilitiesClient.fetchDspDetails(stock.getTicker()));
                processed.put(stock.getTicker(), row);
                log.debug("DSP ticker={} took {} ms (#{})",stock.getTicker(),(System.currentTimeMillis() - tickerStart),++count);

                Thread.sleep(crawlerProperties.getDspRequestDelayMillis());
                if (count % crawlerProperties.getDspProgressLogInterval() == 0) {
                    long elapsed = System.currentTimeMillis() - jobStart;
                    long avg = elapsed / count;
                    log.info("DSP progress: {} tickers, elapsed={} sec, avg={} ms/ticker", count, (elapsed / 1000), avg);
                }
            } catch (RuntimeException e) {
                log.error("DSP stock {} load failed", stock.getTicker(), e);
                try {
                    Thread.sleep(10_000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        persistData(new ArrayList<>(processed.values()));
        auditService.endJobWithSuccessFailureCount(audit, processed.size(), (stocks.size() - processed.size()));

        long totalTime = System.currentTimeMillis() - jobStart;
        log.info("DSP job completed: total={} sec, avg={} ms/ticker",totalTime / 1000,(totalTime / Math.max(1, stocks.size())));
    }


    public void persistData(List<LoadDspTicker> loadDspTickers){
        dspService.saveAllLoadDspTickers(loadDspTickers);

    }

}
