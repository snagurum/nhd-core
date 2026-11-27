package com.nhd.config.loader;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.liquibase.LiquibaseProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

import liquibase.integration.spring.SpringLiquibase;

import javax.sql.DataSource;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LiquibaseProperties.class)
@ConditionalOnProperty(prefix = "spring.liquibase", name = "enabled", matchIfMissing = true)
public class DatabaseMigrationConfig {

    @Bean
    SpringLiquibase liquibase(DataSource dataSource, LiquibaseProperties properties) {
        return migrations(dataSource, properties, properties.getChangeLog(),
                properties.getDefaultSchema(), properties.getLiquibaseSchema());
    }

    @Bean
    @DependsOn("liquibase")
    SpringLiquibase stocksDataLiquibase(DataSource dataSource, LiquibaseProperties properties) {
        return migrations(dataSource, properties,
                "classpath:/db/changelog/stocksdata.changelog-master.yaml", "nse", "nse");
    }

    private SpringLiquibase migrations(DataSource dataSource, LiquibaseProperties properties,
            String changeLog, String defaultSchema, String historySchema) {
        SpringLiquibase liquibase = new SpringLiquibase();
        liquibase.setDataSource(dataSource);
        liquibase.setChangeLog(changeLog);
        liquibase.setDefaultSchema(defaultSchema);
        liquibase.setLiquibaseSchema(historySchema);
        liquibase.setDatabaseChangeLogTable(properties.getDatabaseChangeLogTable());
        liquibase.setDatabaseChangeLogLockTable(properties.getDatabaseChangeLogLockTable());
        if (properties.getParameters() != null) {
            liquibase.setChangeLogParameters(properties.getParameters());
        }
        return liquibase;
    }
}
