package com.example.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "mcp.server")
@Validated
public record McpServerProperties(

    @NotBlank String name,
    @NotBlank String version,
    @NotBlank String description,

    @NotNull @Positive Integer port,

    @NotNull @Validated McpProtocolProperties protocol,

    @NotNull @Validated McpToolsProperties tools,

    @NotNull @Validated McpResourcesProperties resources,

    @NotNull @Validated McpPromptsProperties prompts,

    @NotNull @Validated McpAuthProperties auth,

    @NotNull @Validated McpRateLimitProperties rateLimit,

    @NotNull @Validated McpObservabilityProperties observability
) {

    public record McpProtocolProperties(
        @NotNull @Min(1) @Max(10) Integer maxProtocolVersion,
        @NotNull @Min(1) @Max(10) Integer minProtocolVersion,
        @NotNull Duration requestTimeout,
        @NotNull Duration sessionTimeout,
        @NotNull Boolean enableStreaming
    ) {}

    public record McpToolsProperties(
        @NotNull @Positive Integer maxToolsPerRequest,
        @NotNull Duration toolExecutionTimeout,
        @NotNull Boolean enableToolValidation,
        @NotNull List<String> allowedToolNamespaces
    ) {}

    public record McpResourcesProperties(
        @NotNull @Positive Integer maxResourcesPerRequest,
        @NotNull Duration resourceReadTimeout,
        @NotNull Boolean enableResourceCaching,
        @NotNull Duration cacheTtl
    ) {}

    public record McpPromptsProperties(
        @NotNull @Positive Integer maxPromptsPerRequest,
        @NotNull Duration promptRenderTimeout,
        @NotNull Boolean enablePromptTemplating
    ) {}

    public record McpAuthProperties(
        @NotNull Boolean enabled,
        @NotNull List<String> allowedOrigins,
        @NotNull String jwtIssuer,
        @NotNull String jwtAudience,
        @NotNull Duration tokenExpiry,
        @NotNull Map<String, String> apiKeys
    ) {}

    public record McpRateLimitProperties(
        @NotNull Boolean enabled,
        @NotNull @Positive Integer requestsPerMinute,
        @NotNull @Positive Integer burstCapacity,
        @NotNull Duration windowSize
    ) {}

    public record McpObservabilityProperties(
        @NotNull Boolean enableMetrics,
        @NotNull Boolean enableTracing,
        @NotNull Boolean enableLogging,
        @NotNull String logLevel,
        @NotNull Duration metricsExportInterval
    ) {}
}