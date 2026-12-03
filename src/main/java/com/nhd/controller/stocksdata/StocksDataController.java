package com.nhd.controller.stocksdata;

import com.nhd.dto.stocksdata.DataPage;
import com.nhd.dto.stocksdata.DataQuery;
import com.nhd.models.stocksdata.MomentumStats;
import com.nhd.models.stocksdata.MomentumZStats;
import com.nhd.models.stocksdata.MomentumZStatsScore;
import com.nhd.models.stocksdata.StockPrice;
import com.nhd.models.stocksdata.StockStats;
import com.nhd.models.stocksdata.Stock;
import com.nhd.service.stocksdata.MomentumService;
import com.nhd.service.stocksdata.StockPriceService;
import com.nhd.service.stocksdata.StockStatsService;
import com.nhd.service.stocksdata.StockService;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.Value;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ss/api/v1")
@RequiredArgsConstructor
public class StocksDataController {

    private final StockPriceService stockPriceService;
    private final StockStatsService stockStatsService;
    private final MomentumService momentumService;
    private final StockService stockService;

    @GetMapping({"/stock", "/stock/"})
    public Stock getStockByTickerName(@RequestParam String tickerName){
        return stockService.getStockByTickerName(tickerName);
    }

    @PostMapping("/stock-prices/batch")
    public void saveStockPrice(@RequestBody List<StockPrice> rows) {
        stockPriceService.saveAll(rows);
    }

    @PostMapping("/stock-prices/date")
    public DataPage<StockPrice> dateStockPrice(@RequestBody DataQuery q) {
        return DataPage.from(
                stockPriceService.getStockPricesFromDate(q.getDate(), q.getTickers(), page(q)));
    }

    @PostMapping("/stock-prices/ticker")
    public DataPage<StockPrice> tickerStockPrice(@RequestBody DataQuery q) {
        return DataPage.from(stockPriceService.getByTicker(q.getTicker(), q.getDate(), page(q)));
    }

    @PostMapping("/stock-prices/tickers")
    public Map<String, List<StockPrice>> tickersStockPrice(@RequestBody DataQuery q) {
        return stockPriceService.getStockPricesForTickers(q.getTickers(), q.getDate());
    }

    @PostMapping("/stock-stats/batch")
    public void saveStockStats(@RequestBody List<StockStats> rows) {
        stockStatsService.saveAll(rows);
    }

    @PostMapping("/stock-stats/date")
    public DataPage<StockStats> dateStockStats(@RequestBody DataQuery q) {
        return DataPage.from(
                stockStatsService.getStockStatsForDate(q.getDate(), q.getTickers(), page(q)));
    }

    @PostMapping("/stock-stats/ticker")
    public DataPage<StockStats> tickerStockStats(@RequestBody DataQuery q) {
        return DataPage.from(stockStatsService.findByTicker(q.getTicker(), q.getDate(), page(q)));
    }

    @PostMapping("/stock-stats/tickers")
    public Map<String, List<StockStats>> tickersStockStats(@RequestBody DataQuery q) {
        return stockStatsService.getStockStatsForTickers(q.getTickers(), q.getDate());
    }

    @PostMapping("/momentum-stats/batch")
    public void saveMomentumStats(@RequestBody List<MomentumStats> rows) {
        momentumService.saveMomentumStats(rows);
    }

    @PostMapping("/momentum-stats/date")
    public DataPage<MomentumStats> dateMomentumStats(@RequestBody DataQuery q) {
        return DataPage.from(
                momentumService.getMomentumStatsForDate(q.getDate(), q.getTickers(), page(q)));
    }

    @PostMapping("/momentum-z-stats/batch")
    public void saveMomentumZStats(@RequestBody List<MomentumZStats> rows) {
        momentumService.saveMomentumZStats(rows);
    }

    @PostMapping("/momentum-z-scores/batch")
    public void saveMomentumZStatsScore(@RequestBody List<MomentumZStatsScore> rows) {
        momentumService.saveMomentumZStatsScores(rows);
    }

    @PostMapping("/momentum-z-stats/date")
    public OptionalResult zDate(@RequestBody DataQuery q) {
        return new OptionalResult(
                momentumService.getMomentumZStatsForDate(q.getDate(), q.getTickerListName()));
    }

    @Value
    @Builder
    public static class OptionalResult {
        MomentumZStats value;
    }

    @PostMapping("/active-tickers")
    public List<String> activeTickers() {
        return stockService.getAllActiveTickers();
    }

    private PageRequest page(DataQuery q) {
        int pageNumber = q.getPage() == null ? 0 : q.getPage();
        int pageSize = q.getSize() == null ? 2000 : q.getSize();
        if (pageNumber < 0 || pageSize < 1 || pageSize > 10000)
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid page or size (max 10000)");
        return PageRequest.of(pageNumber, pageSize);
    }
}
