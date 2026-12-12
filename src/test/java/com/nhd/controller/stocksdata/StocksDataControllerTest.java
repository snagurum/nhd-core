package com.nhd.controller.stocksdata;

import com.nhd.models.stocksdata.Stock;
import com.nhd.models.stocksdata.StockPrice;
import com.nhd.models.stocksdata.StockStats;
import com.nhd.service.stocksdata.MomentumService;
import com.nhd.service.stocksdata.StockPriceService;
import com.nhd.service.stocksdata.StockService;
import com.nhd.service.stocksdata.StockStatsService;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StocksDataControllerTest {
    private MockMvc mvc;
    private StockPriceService prices;
    private StockStatsService stats;
    private MomentumService momentum;
    private StockService stocks;

    @BeforeEach
    void setup() {
        prices = mock(StockPriceService.class);
        stats = mock(StockStatsService.class);
        momentum = mock(MomentumService.class);
        stocks = mock(StockService.class);
        mvc =
                MockMvcBuilders.standaloneSetup(
                                new StocksDataController(prices, stats, momentum, stocks))
                        .build();
    }

    @Test
    void stockLookupAcceptsBothTrailingSlashForms() throws Exception {
        var stock = new Stock();
        stock.setTicker("INFY");
        when(stocks.getStockByTickerName("INFY")).thenReturn(stock);

        for (String url : List.of("/core/ss/api/v1/stock", "/core/ss/api/v1/stock/")) {
            mvc.perform(get(url).contextPath("/core").param("tickerName", "INFY"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ticker").value("INFY"));
        }
    }

    @Test
    void retiredPublicStockStatsRouteIsNotExposed() throws Exception {
        mvc.perform(get("/ss/api/v1/stockStats").param("fromDate", "2026-01-01"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(stats);
    }

    @Test
    @SuppressWarnings("unchecked")
    void stockStatsIndicatorsSurviveHttpWriteAndRead() throws Exception {
        mvc.perform(
                        post("/ss/api/v1/stock-stats/batch")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
[{"ticker":"TCS","priceDate":"2026-01-01","rsi14":63.12345678,"rsi7":71.87654321,"r2v1yr":1.23456789,"r2v6m":2.25,"r2v3m":3.5,"r2v1m":4.75,"dropPercentage":-12.34567890}]
"""))
                .andExpect(status().isOk());
        ArgumentCaptor<List<StockStats>> captor = ArgumentCaptor.forClass(List.class);
        verify(stats).saveAll(captor.capture());
        StockStats row = captor.getValue().get(0);
        assertEquals(0, new BigDecimal("63.12345678").compareTo(row.getRsi14()));
        assertEquals(0, new BigDecimal("71.87654321").compareTo(row.getRsi7()));
        assertEquals(0, new BigDecimal("1.23456789").compareTo(row.getR2v1yr()));
        assertEquals(0, new BigDecimal("2.25").compareTo(row.getR2v6m()));
        assertEquals(0, new BigDecimal("3.5").compareTo(row.getR2v3m()));
        assertEquals(0, new BigDecimal("4.75").compareTo(row.getR2v1m()));
        assertEquals(0, new BigDecimal("-12.34567890").compareTo(row.getDropPercentage()));
        when(stats.getStockStatsForDate(LocalDate.of(2026, 1, 1), null, PageRequest.of(0, 2000)))
                .thenReturn(new PageImpl<>(List.of(row)));
        mvc.perform(
                        post("/ss/api/v1/stock-stats/date")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"date":"2026-01-01"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].rsi14").value(63.12345678))
                .andExpect(jsonPath("$.content[0].rsi7").value(71.87654321))
                .andExpect(jsonPath("$.content[0].r2v1yr").value(1.23456789))
                .andExpect(jsonPath("$.content[0].r2v6m").value(2.25))
                .andExpect(jsonPath("$.content[0].r2v3m").value(3.5))
                .andExpect(jsonPath("$.content[0].r2v1m").value(4.75))
                .andExpect(jsonPath("$.content[0].dropPercentage").value(-12.34567890));
    }

    @Test
    void dateQueryReturnsStablePageAndPreservesFilters() throws Exception {
        var date = LocalDate.of(2026, 1, 1);
        var row = new StockPrice();
        row.setTicker("TCS");
        row.setPriceDate(date);
        row.setClose(new BigDecimal("123.4500"));
        when(prices.getStockPricesFromDate(date, List.of("TCS", "INFY"), PageRequest.of(1, 1)))
                .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(1, 1), 3));
        mvc.perform(
                        post("/ss/api/v1/stock-prices/date")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
{"date":"2026-01-01","tickers":["TCS","INFY"],"page":1,"size":1}
"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].ticker").value("TCS"))
                .andExpect(jsonPath("$.content[0].priceDate").value("2026-01-01"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void batchDeserializesIntoEntityAndDelegatesToTransactionalService() throws Exception {
        mvc.perform(
                        post("/ss/api/v1/stock-prices/batch")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
[{"ticker":"TCS","priceDate":"2026-01-01","close":123.4500}]
"""))
                .andExpect(status().isOk());
        ArgumentCaptor<List<StockPrice>> captor = ArgumentCaptor.forClass(List.class);
        verify(prices).saveAll(captor.capture());
        assertEquals(LocalDate.of(2026, 1, 1), captor.getValue().get(0).getPriceDate());
        assertEquals(0, new BigDecimal("123.4500").compareTo(captor.getValue().get(0).getClose()));
    }

    @Test
    void allDestinationsHaveWriteRoutes() throws Exception {
        for (String resource :
                List.of("stock-stats", "momentum-stats", "momentum-z-stats", "momentum-z-scores")) {
            mvc.perform(
                            post("/ss/api/v1/" + resource + "/batch")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("[]"))
                    .andExpect(status().isOk());
        }
        verify(stats).saveAll(List.of());
        verify(momentum).saveMomentumStats(List.of());
        verify(momentum).saveMomentumZStats(List.of());
        verify(momentum).saveMomentumZStatsScores(List.of());
    }

    @Test
    void missingZStatsAndActiveTickersHaveExplicitContracts() throws Exception {
        mvc.perform(
                        post("/ss/api/v1/momentum-z-stats/date")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"date":"2026-01-01","tickerListName":"Nifty50"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"value\":null}"));
        when(stocks.getAllActiveTickers()).thenReturn(List.of("TCS"));
        mvc.perform(
                        post("/ss/api/v1/active-tickers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isOk())
                .andExpect(content().json("[\"TCS\"]"));
    }

    @Test
    void rejectsInvalidPageSizeBeforeCallingDatabase() throws Exception {
        mvc.perform(
                        post("/ss/api/v1/stock-prices/date")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"date":"2026-01-01","page":0,"size":10001}
                                        """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(prices);
    }
}
