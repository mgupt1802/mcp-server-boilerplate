package com.example.mcp.observability;

import com.example.mcp.config.ObservabilityProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ObservabilityConfig {

    private static final Logger log = LoggerFactory.getLogger(ObservabilityConfig.class);

    @Bean
    public MeterRegistryCustomizer<MeterRegistry> meterRegistryCustomizer(ObservabilityProperties properties) {
        return registry -> {
            properties.metrics().defaultTags().forEach(registry.config()::commonTags);
        };
    }

    @Bean
    public ObservationRegistry observationRegistry() {
        return ObservationRegistry.create();
    }

    @Bean
    @ConditionalOnProperty(prefix = "observability.logging", name = "structuredLogging", havingValue = "true", matchIfMissing = true)
    public StructuredLoggingConfig structuredLoggingConfig(ObservabilityProperties properties) {
        return new StructuredLoggingConfig(properties);
    }

    public static class StructuredLoggingConfig {
        private final ObservabilityProperties properties;

        public StructuredLoggingConfig(ObservabilityProperties properties) {
            this.properties = properties;
            log.info("Structured logging enabled with format: {}", properties.logging().logFormat());
        }
    }
}// Refactor: extract observability config to separate class
