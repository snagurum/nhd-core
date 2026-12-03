package com.nhd.batch;


import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.LoadBspTicker;
import com.nhd.models.loader.Stock;
import com.nhd.config.loader.LoaderCrawlerProperties;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.BspService;
import com.nhd.service.loader.StockDateProjection;
import com.nhd.service.loader.StockService;
import com.nhd.util.DateSplitter;
import com.nhd.util.DateUtil;
import com.nhd.util.JobName;
import com.nhd.util.DateSplitter.DatePair;
import com.web.crawler.Bot;
import com.web.crawler.BotUtil;
import com.web.crawler.Page;
import com.web.crawler.PageLoadException;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.yaml.snakeyaml.constructor.Constructor;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;

import org.apache.commons.lang3.SerializationUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;


@Component
public class BspRunner {

    private static final Logger log = LoggerFactory.getLogger(BspRunner.class);

    private static final Bot BSP_BOT;

    static {        
        Yaml yaml = new Yaml(new Constructor(Bot.class, new LoaderOptions()));
        InputStream inputStream = BspRunner.class.getClassLoader().getResourceAsStream("yamlConfigs/bsp.yaml");
         BSP_BOT = yaml.load(inputStream);
        log.info(BSP_BOT.toString());       
    }

    private final BspService bspService;

    private final StockService stockService;

    private final AuditService auditService;

    private final Integer stocksPerRun;
    private final LoaderCrawlerProperties crawlerProperties;

    public BspRunner(
        BspService bspService,
        StockService stockService,
        AuditService auditService,
        @Value("${loader.bsp_ticker.stocks_per_run}") Integer stocksPerRun,
        LoaderCrawlerProperties crawlerProperties
    ) {
        this.bspService = bspService;
        this.stockService = stockService;
        this.auditService = auditService;
        this.stocksPerRun = stocksPerRun;
        this.crawlerProperties = crawlerProperties;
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

                Bot bot = runJob0(item);
                List<LoadBspTicker> loadBspTickers = buildObjects(bot);
                // item.setHistoryLoaded(true);
                persistData(loadBspTickers);
                stockService.markBspLoadAttempt(item.getTicker(), LocalDate.now());
                processedTickers.add(item.getTicker());
                auditService.endJobWithSuccessFailureCount(bspUnit,loadBspTickers.size(),0);
                log.info("bsp ticker loaded for ticker = ( #{}) {}, count = {}, ",(++count),item.getTicker(),loadBspTickers.size());

            } catch(PageLoadException e){
                log.error(e.getMessage(), e);
                auditService.failJobWithSuccessFailureCount(bspUnit, 0, 1);
                jobFailure = true;
                break;
            } catch ( IOException | InterruptedException  e) {
                log.error(e.getMessage(), e);
                auditService.failJobWithSuccessFailureCount(bspUnit, 0, 1);
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                continue;
            }
        }
        
        log.info( "BSP Loader End: Total = {},  Retrieved = {}", remainingStockDateProjections.size(), processedTickers.size());
        if(jobFailure)
            auditService.failJobWithSuccessFailureCount(audit,processedTickers.size(),(remainingStockDateProjections.size()-processedTickers.size()));
        else
            auditService.endJobWithSuccessFailureCount(audit,processedTickers.size(),(remainingStockDateProjections.size()-processedTickers.size()));
    }

    public List<LoadBspTicker> buildObjects(Bot bot) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        List<LoadBspTicker> allLoadBspTickers = new ArrayList<>();

        for (Page page : bot.getPages()) {
            if(page.getPersistantData()){
                List<LoadBspTicker> loadBspTickers = mapper.readValue(page.getResponseData(), new TypeReference<List<LoadBspTicker>>() {});
                allLoadBspTickers.addAll(loadBspTickers);
            }
        }
        
        return allLoadBspTickers;
    }

    public Bot runJob0(StockDateProjection stockDateProjection) throws PageLoadException, IOException, InterruptedException{
        Bot bspBot = SerializationUtils.clone(BSP_BOT);
        Map<String,String> gParam = Map.of(
            "$gParam1$",stockDateProjection.getTicker(),
            "$gParam2$",bspHistoricalDownloadSeries
        );
        BotUtil botUtil = new BotUtil(bspBot, gParam, crawlerProperties);
        Page templatePage = bspBot.getPages().remove(bspBot.getPages().size()-1);

        LocalDate endDate = LocalDate.now();
        List<DatePair> datePairs = DateSplitter.splitByYear(stockDateProjection.getLatestDate(), endDate);
        for(DatePair datePair: datePairs){
            Page page = SerializationUtils.clone(templatePage);
            log.trace("Page info : {}", page);
            page.setUrl(page.getUrl().replace("$startDate1$",DateUtil.getDateStr_ddMMyyyy(datePair.startDate())));
            page.setUrl(page.getUrl().replace("$endDate1$",DateUtil.getDateStr_ddMMyyyy(datePair.endDate())));
            bspBot.getPages().add(page);
        }

        botUtil.process();
        return bspBot;
    }

    public void persistData(List <LoadBspTicker> loadBspTickers, Stock stock){
        bspService.saveAllLoadBspTickers(loadBspTickers);
        stockService.saveStock(stock);
    }

    public void persistData(List <LoadBspTicker> loadBspTickers){
        bspService.saveAllLoadBspTickers(loadBspTickers);
    }

}
