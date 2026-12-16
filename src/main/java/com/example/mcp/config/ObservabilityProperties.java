package com.example.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.Map;

@ConfigurationProperties(prefix = "observability")
@Validated
public record ObservabilityProperties(

    @NotNull @Validated MetricsProperties metrics,

    @NotNull @Validated TracingProperties tracing,

    @NotNull @Validated LoggingProperties logging,

    @NotNull @Validated HealthProperties health
) {

    public record MetricsProperties(
        @NotNull Boolean enabled,
        @NotNull Duration exportInterval,
        @NotNull String prometheusPushGatewayUrl,
        @NotNull Map<String, String> defaultTags
    ) {}

    public record TracingProperties(
        @NotNull Boolean enabled,
        @NotNull String serviceName,
        @NotNull String zipkinEndpoint,
        @NotNull Double sampleRate,
        @NotNull Map<String, String> baggageHeaders
    ) {}

    public record LoggingProperties(
        @NotNull Boolean structuredLogging,
        @NotNull String logFormat,
        @NotNull String logLevel,
        @NotNull Boolean includeTraceId,
        @NotNull Boolean includeSpanId,
        @NotNull Map<String, String> mdcKeys
    ) {}

    public record HealthProperties(
        @NotNull Boolean enabled,
        @NotNull @Positive Integer probeIntervalSeconds,
        @NotNull @Positive Integer timeoutSeconds,
        @NotNull Map<String, String> customChecks
    ) {}
}