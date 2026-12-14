package com.nhd.service.loader;

import com.nhd.dto.loader.LoadBspTickerDTO;
import com.nhd.models.loader.LoadBspTicker;
import com.nhd.repository.loader.LoadBspTickerRepository;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BspService {

    private static final int JDBC_BATCH_SIZE = 1000;

    private final LoadBspTickerRepository loadBspTickersRepo;
    private final JdbcTemplate jdbcTemplate;

    public List<StockDateProjection> getBspLoadPendingStockDatesWithLimit( int rowCount){
        return getBspLoadPendingStockDatesWithLimit(rowCount, null);
    }

    public List<StockDateProjection> getBspLoadPendingStockDatesWithLimit(int rowCount, String tickerPattern) {
        return loadBspTickersRepo.getBspLoadPendingStockDatesWithLimit(tickerPattern, Limit.of(rowCount));
    }


    public List<LoadBspTicker> getBspTickers(String ticker, Date date){
        if(date == null){
            return loadBspTickersRepo.findByTicker(ticker);
        } else {
            return loadBspTickersRepo.findByTickerFromDate(ticker, date);
        }
    }

    @Transactional
    public void saveAllLoadBspTickers(List<LoadBspTicker> tickers) {
        if (tickers == null || tickers.isEmpty()) {
            return;
        }

        // INSERT ... SELECT keeps duplicate keys in separate statements even with JDBC batch rewriting enabled.
        jdbcTemplate.batchUpdate("""
                INSERT INTO lt.load_bsp_ticker AS bsp (
                    ticker, price_date, series, vwap, high52, low52,
                    trade_close_price, ltp, trade_open_price, trade_prev_close_price,
                    trade_high_price, trade_low_price, trade_value, no_of_trade_qty, no_of_trades
                )
                SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?
                ON CONFLICT (ticker, price_date, series) DO UPDATE SET
                    vwap = COALESCE(EXCLUDED.vwap, bsp.vwap),
                    high52 = COALESCE(EXCLUDED.high52, bsp.high52),
                    low52 = COALESCE(EXCLUDED.low52, bsp.low52),
                    trade_close_price = COALESCE(EXCLUDED.trade_close_price, bsp.trade_close_price),
                    ltp = COALESCE(EXCLUDED.ltp, bsp.ltp),
                    trade_open_price = COALESCE(EXCLUDED.trade_open_price, bsp.trade_open_price),
                    trade_prev_close_price = COALESCE(EXCLUDED.trade_prev_close_price, bsp.trade_prev_close_price),
                    trade_high_price = COALESCE(EXCLUDED.trade_high_price, bsp.trade_high_price),
                    trade_low_price = COALESCE(EXCLUDED.trade_low_price, bsp.trade_low_price),
                    trade_value = COALESCE(EXCLUDED.trade_value, bsp.trade_value),
                    no_of_trade_qty = COALESCE(EXCLUDED.no_of_trade_qty, bsp.no_of_trade_qty),
                    no_of_trades = COALESCE(EXCLUDED.no_of_trades, bsp.no_of_trades)
                """, tickers, JDBC_BATCH_SIZE, (statement, ticker) -> {
            statement.setString(1, ticker.getTicker());
            statement.setString(2, ticker.getPriceDate());
            statement.setString(3, ticker.getSeries());
            statement.setString(4, ticker.getVwap());
            statement.setString(5, ticker.getHigh52());
            statement.setString(6, ticker.getLow52());
            statement.setString(7, ticker.getTradeClosePrice());
            statement.setString(8, ticker.getLtp());
            statement.setString(9, ticker.getTradeOpenPrice());
            statement.setString(10, ticker.getTradePrevClosePrice());
            statement.setString(11, ticker.getTradeHighPrice());
            statement.setString(12, ticker.getTradeLowPrice());
            statement.setString(13, ticker.getTradeValue());
            statement.setString(14, ticker.getNoOfTradeQty());
            statement.setString(15, ticker.getNoOfTrades());
        });
    }

    public List<LocalDate> getDistinctPriceDates(){
        DateTimeFormatter formatter = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("dd-MMM-yyyy")
            .toFormatter(Locale.ENGLISH);

        return loadBspTickersRepo.findDistinctPriceDates().stream()
            .map(dateStr -> LocalDate.parse(dateStr, formatter)) // Pass the formatter here
            .collect(Collectors.toList());
    }

    public Page<LoadBspTickerDTO> getBspsByPriceDate(LocalDate date, Pageable pageable) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH);
        String formattedDate = date.format(formatter);
        return loadBspTickersRepo.findByPriceDate(formattedDate, pageable)
            .map(this::convertToDTO);
    }


    public Page<LoadBspTickerDTO> getBspsByPriceDateAndTicker(LocalDate date, String ticker, Pageable pageable) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH);
        String formattedDate = date.format(formatter);
        return loadBspTickersRepo.findByPriceDateAndTicker(formattedDate, ticker, pageable)
            .map(this::convertToDTO);
    }

    public Page<LoadBspTickerDTO> getBspsByPriceDateAndTickerIn(LocalDate date, List<String> tickers, Pageable pageable) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH);
        String formattedDate = date.format(formatter);
        return loadBspTickersRepo.findByPriceDateAndTickerIn(formattedDate, tickers, pageable)
            .map(this::convertToDTO);
    }

    public Page<LoadBspTickerDTO> getBspsByPriceDateAndTickerStartingWith(LocalDate date, String ticker, Pageable pageable) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH);
        String formattedDate = date.format(formatter);
        return loadBspTickersRepo.findByPriceDateAndTickerStartingWith(formattedDate, ticker, pageable)
            .map(this::convertToDTO);
    }

    private LoadBspTickerDTO convertToDTO(LoadBspTicker bsp){
        LoadBspTickerDTO bspDto = new LoadBspTickerDTO();
        bspDto.setId(bsp.getId());
        bspDto.setTicker(bsp.getTicker());
        bspDto.setPriceDate(bsp.getPriceDate());
        bspDto.setSeries(bsp.getSeries());
        bspDto.setVwap(bsp.getVwap());
        bspDto.setHigh52(bsp.getHigh52());
        bspDto.setLow52(bsp.getLow52());
        bspDto.setTradeClosePrice(bsp.getTradeClosePrice());
        bspDto.setTradeOpenPrice(bsp.getTradeOpenPrice());
        bspDto.setTradePrevClosePrice(bsp.getTradePrevClosePrice());
        bspDto.setTradeHighPrice(bsp.getTradeHighPrice());
        bspDto.setTradeLowPrice(bsp.getTradeLowPrice());
        bspDto.setTradeValue(bsp.getTradeValue());
        bspDto.setNoOfTradeQty(bsp.getNoOfTradeQty());
        bspDto.setNoOfTrades(bsp.getNoOfTrades());
        return bspDto;
    }
}
