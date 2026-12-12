DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'nse' AND table_name = 'stock_stats'
          AND column_name = 'return_2_volatility'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'nse' AND table_name = 'stock_stats'
          AND column_name = 'r2v_1yr'
    ) THEN
        ALTER TABLE nse.stock_stats RENAME COLUMN return_2_volatility TO r2v_1yr;
    END IF;
END $$;

ALTER TABLE nse.stock_stats
    ADD COLUMN IF NOT EXISTS r2v_1yr NUMERIC(18,8),
    ADD COLUMN IF NOT EXISTS r2v_6m NUMERIC(18,8),
    ADD COLUMN IF NOT EXISTS r2v_3m NUMERIC(18,8),
    ADD COLUMN IF NOT EXISTS r2v_1m NUMERIC(18,8);
