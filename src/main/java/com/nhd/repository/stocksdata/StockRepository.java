package com.nhd.repository.stocksdata;


import com.nhd.models.stocksdata.Stock;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("stocksDataStockRepository")
public interface StockRepository extends JpaRepository<Stock, Long> {

    @Query("SELECT s.ticker FROM StocksDataStock s WHERE s.active = :active")
    List<String> findTickersByActive(@Param("active") boolean active);

    default List<String> findTickersByActive() {
        return findTickersByActive(true);
    }

    public Stock findByTicker(String ticker);
}

