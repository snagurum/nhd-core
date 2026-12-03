package com.nhd.service.stocksdata;

import com.nhd.models.stocksdata.Stock;
import com.nhd.repository.stocksdata.StockRepository;

import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestParam;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Service("stocksDataStockService")
@RequiredArgsConstructor
public class StockService {

    private static final Logger log = LoggerFactory.getLogger(StockService.class);

    private final StockRepository stockRepository;

    public List<String> getAllActiveTickers() {
        return stockRepository.findTickersByActive();
    }

    public Stock getStockByTickerName(@RequestParam String  tickerName) {
        return stockRepository.findByTicker(tickerName);
    }

}

