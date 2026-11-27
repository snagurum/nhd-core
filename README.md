# nhd-loader

The application serves the existing loader endpoints under `/core/loader` and stock-data endpoints under `/core/stocksdata/api/v1`. For example, use `GET /core/loader/help` for loader routes and `POST /core/stocksdata/api/v1/stock-stats/date` with a JSON body containing `date` and optional `tickers`, `page`, and `size`.

The same datasource must have access to both `lt` and `nse`. Provision both schemas before starting the application. Liquibase uses `lt.databasechangelog` for loader changes and `nse.databasechangelog` for stock-data changes. Migration SQL lives under `db/changelog/loader` for `lt` and `db/changelog/stockstats` for `nse`. Both changelogs retain their original logical changeset paths so existing migration histories are reused. If the existing NSE migration history is still in the processor schema, use the history-copy script documented in `../nhd-processor/ops/migrate-stocksdata-liquibase-history.sql` before starting the merged loader.

During cutover, stop the standalone stocksdata service, start the merged loader, and point the processor at the merged routes. Local defaults are `http://localhost:8080/core/loader` for `LOADER_URL` and `http://localhost:8080/core/stocksdata` for `STOCKSDATA_URL`.
