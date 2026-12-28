package com.sdui.platform.config;

import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlywayConfig {

    /**
     * Flowable creates its own ACT_* tables in the same schema. If it starts first, Flyway sees a
     * non-empty schema without history; baselining at 0 lets V1 still run.
     */
    @Bean
    FlywayConfigurationCustomizer sduiFlywayCustomizer() {
        return configuration -> configuration.baselineOnMigrate(true).baselineVersion("0");
    }
}
