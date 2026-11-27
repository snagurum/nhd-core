package com.nhd.controller.loader;

import com.nhd.dto.loader.LoadBspTickerDTO;
import com.nhd.dto.loader.LoadDspTickerDTO;
import com.nhd.models.loader.LoadBspTicker;
import com.nhd.models.loader.LoadDspTicker;
import com.nhd.models.loader.Stock;
import com.nhd.service.loader.BspService;
import com.nhd.service.loader.DspService;
import com.nhd.service.loader.StockService;

import lombok.AllArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/loader")
@AllArgsConstructor
public class DataController {

    private static final Logger log = LoggerFactory.getLogger(DataController.class);

    private DspService dspService ;

    private BspService bspService ;

    private StockService stockService ;

    @GetMapping("/stocks")
    public List<Stock> getStocks() {
        return stockService.getStocks();
    }

    @GetMapping("/bsp/search")
    public PagedModel<LoadBspTickerDTO> getBspByDate(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) List<String> tickers,
            Pageable pageable) {

        List<String> cleanTickers = tickers == null ? Collections.emptyList() :
                tickers.stream()
                    .filter(t -> t != null && !t.trim().isEmpty())
                    .map(String::trim)
                    .collect(Collectors.toList());
        Page<LoadBspTickerDTO> pages;

        if (cleanTickers.isEmpty()) {
            pages = bspService.getBspsByPriceDate(date, pageable);
        } else if (cleanTickers.size() == 1 && cleanTickers.get(0).length() == 1) {
            String tickerValue = cleanTickers.get(0);
            pages = bspService.getBspsByPriceDateAndTickerStartingWith(date, tickerValue, pageable);
        } else {
            pages = bspService.getBspsByPriceDateAndTickerIn(date, cleanTickers, pageable);
        }

        return new PagedModel<>(pages);
    }


    @GetMapping("/bsp/tradingDates")
    public List<LocalDate> getBspTradingDates(){
        return bspService.getDistinctPriceDates();

    }


    @GetMapping("/dsp/search")
    public PagedModel<LoadDspTickerDTO> getDspByDate(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false)  String ticker,
        Pageable pageable){

        Optional<String> tickerOpt = Optional.ofNullable(ticker).map(String::trim).filter(t -> !t.isEmpty());
        Page<LoadDspTickerDTO> pages = null;
        if(tickerOpt.isEmpty()){
            pages = dspService.getDspsByPriceDate(date, pageable);
        }else{
            String tickerValue = tickerOpt.get();
            pages = dspService.getDspsByPriceDateAndTickerStartingWith(date, tickerValue, pageable);
        }
        return new PagedModel<>(pages);
    }


    @GetMapping("/bsp")
    public List<LoadBspTicker> getBspTicker(@RequestParam String ticker, @RequestParam Optional<String> fromDate) {
        Date date = null;
        if(fromDate.isPresent())
            date = Date.valueOf(fromDate.get());
        return bspService.getBspTickers(ticker,date);
    }

    @GetMapping("/dsp")
    public List<LoadDspTicker> getDspTicker(@RequestParam String ticker, @RequestParam Optional<String> fromDate) {
        Date date = null;
        if(fromDate.isPresent())
            date = Date.valueOf(fromDate.get());
        return dspService.getDspTickers(ticker,date);
    }

}
