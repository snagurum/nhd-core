# nhd-core

The application serves the existing loader endpoints under `/core/ld` and stock-data endpoints under `/core/ss/api/v1`. For example, use `GET /core/ld/help` for loader routes and `POST /core/ss/api/v1/stock-stats/date` with a JSON body containing `date` and optional `tickers`, `page`, and `size`.

The same datasource must have access to both `lt` and `nse`. Provision both schemas before starting the application. Liquibase uses `lt.databasechangelog` for loader changes and `nse.databasechangelog` for stock-data changes. Migration SQL lives under `db/changelog/loader` for `lt` and `db/changelog/stockstats` for `nse`. Both changelogs retain their original logical changeset paths so existing migration histories are reused. If the existing NSE migration history is still in the processor schema, use the history-copy script documented in `../nhd-processor/ops/migrate-stocksdata-liquibase-history.sql` before starting the merged loader.

During cutover, stop the standalone stocksdata service, start the merged loader, and point the processor at the merged routes. Local defaults are `http://localhost:8080/core/ld` for `LOADER_URL` and `http://localhost:8080/core/ss` for `STOCKSDATA_URL`.

## Kubernetes cutover

Build and publish the image referenced by [deploy/nhd-core.yaml](deploy/nhd-core.yaml) before applying the manifest. It creates the **nhd-core-config** ConfigMap and reads database credentials from the dedicated **nhd-core-db-secret** Secret. It runs one replica per node, with scheduling disabled initially.

You can start **nhd-core** with scheduling disabled while the old DSP run finishes. After it finishes, scale the old **nhd-loader** Deployment to zero and wait for its pods to terminate. Set **SCHEDULER_NODE** to **node2022** in the manifest and apply it again to enable scheduling there.

Point deployed processor clients at **http://core-service.nse.svc.cluster.local:8080/core/ld** for **LOADER_URL** and **http://core-service.nse.svc.cluster.local:8080/core/ss** for **STOCKSDATA_URL**. The frontend Nginx upstream uses **core-service** as well.

### Create the database Secret

Create **nhd-core-db-secret** before applying the Deployment. If the current database credentials should carry over, run this from PowerShell with the intended Kubernetes context selected:

```powershell
$existing = kubectl -n nse get secret nhd-loader-secret -o json | ConvertFrom-Json
if ($LASTEXITCODE -ne 0 -or !$existing.data.DB_USERNAME -or !$existing.data.DB_PWD) {
    throw 'Could not read the existing database Secret keys'
}
@{
    apiVersion = 'v1'
    kind = 'Secret'
    metadata = @{ name = 'nhd-core-db-secret'; namespace = 'nse' }
    type = 'Opaque'
    data = @{
        DB_USERNAME = $existing.data.DB_USERNAME
        DB_PWD = $existing.data.DB_PWD
    }
} | ConvertTo-Json -Depth 4 | kubectl create -f -
```

For separate database credentials, use [the Secret template](deploy/nhd-core-db-secret.yaml.example) outside the repository. The configured database must already have the **lt** and **nse** schemas, and the database user must be able to access both Liquibase histories. Liquibase runs at startup even with cron scheduling disabled.
