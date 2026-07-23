package com.tys.legalbases.config;

import com.tys.legalbases.infrastructure.external.FeignRequestLogger;
import feign.Logger;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @deprecated External norm-source integration is moving to the legaltech-tools
 * service (see /api/tools/norm-sources) so tools can scale independently.
 * Kept for binary compatibility; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
@Configuration
public class FeignConfig {

    @Bean
    Logger.Level feignLoggerLevel() {
        return Logger.Level.FULL; // Log everything including headers and body
    }

    @Bean
    public FeignRequestLogger feignRequestLogger() {
        return new FeignRequestLogger();
    }
}
