package com.nhd.service.loader;

import com.nhd.models.loader.Holiday;
import com.nhd.models.loader.LoadTicker;
import com.nhd.models.loader.Stock;
import com.nhd.repository.loader.HolidayRepository;
import com.nhd.repository.loader.LoadTickerRepository;
import com.nhd.repository.loader.StockRepository;

import org.springframework.data.domain.Limit;
import org.springframework.data.util.Streamable;
import org.springframework.stereotype.Service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.List;

@Service
@AllArgsConstructor
@Slf4j
public class StockService {

    LoadTickerRepository loadTickerRepo;

    StockRepository stockRepo;


    HolidayRepository holidayRepository;


    public List<Stock> getActiveTickers(){
        return stockRepo.getActiveTickers();
    }

    public List<Stock> noHistoryStocks(){
        return stockRepo.noHistoryStocks();
    }


    public List<Stock> noHistoryStocksWithLimit(int rowsCount){
        return stockRepo.noHistoryStocksWithLimit(Limit.of(rowsCount));
    }

    public List<Stock> getStocks(){ return Streamable.of(stockRepo.findAll()).toList();}

    public Stock saveStock(Stock stock){
        return stockRepo.save(stock);
        }

    public void markBspLoadAttempt(String ticker, LocalDate attemptDate){
        stockRepo.updateBspLoadedDate(ticker, attemptDate);
    }

    public void saveAllLoadTickers(List<LoadTicker> tickers){

        log.info("truncating load_tickers table");
        loadTickerRepo.truncateTable();
        log.info("populating load_tickers table {}", tickers.size());
        loadTickerRepo.saveAll(tickers);
        log.info("marking new tickers...");
        loadTickerRepo.markNewTickers();
        log.info("adding new tickers");
        loadTickerRepo.addNewStocks();
    }

    public boolean isTodayAHoliday() {
        return holidayRepository.existsByHolidayDateAndActiveTrue(LocalDate.now());
    }

    public Holiday findByHolidayDate(LocalDate date){
        return holidayRepository.findByHolidayDate(date);
    }

    public void saveAllHolidays(List<Holiday> holidays){
        holidayRepository.saveAll(holidays);
    }
}
