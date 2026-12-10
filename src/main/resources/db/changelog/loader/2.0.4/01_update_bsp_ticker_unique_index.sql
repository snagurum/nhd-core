CREATE UNIQUE INDEX IF NOT EXISTS idx_load_bsp_ticker_ticker_date_series
    ON lt.load_bsp_ticker (ticker, price_date, series);

DROP INDEX IF EXISTS lt.idx_load_bsp_ticker_unique;
