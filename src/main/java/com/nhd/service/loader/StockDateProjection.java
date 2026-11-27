package com.nhd.service.loader;

public interface StockDateProjection {
    String getTicker();
    java.time.LocalDate getLatestDate();
}

