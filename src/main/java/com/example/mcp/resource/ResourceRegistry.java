package com.example.mcp.resource;

import com.example.mcp.config.McpServerProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Component
public class ResourceRegistry {

    private static final Logger log = LoggerFactory.getLogger(ResourceRegistry.class);

    private final McpServerProperties properties;
    private final ObjectMapper objectMapper;
    private final ObservationRegistry observationRegistry;

    private final Map<String, ResourceDefinition> resourceDefinitions = new ConcurrentHashMap<>();
    private final Map<String, Supplier<JsonNode>> resourceSuppliers = new ConcurrentHashMap<>();
    private final Map<String, List<String>> subscriptions = new ConcurrentHashMap<>();

    public ResourceRegistry(
            McpServerProperties properties,
            ObjectMapper objectMapper,
            ObservationRegistry observationRegistry) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.observationRegistry = observationRegistry;
    }

    @PostConstruct
    public void registerBuiltInResources() {
        registerResource(new ResourceDefinition(
                "mcp://server/info",
                "Server Information",
                "Basic information about the MCP server",
                "application/json",
                this::provideServerInfo
        ));

        registerResource(new ResourceDefinition(
                "mcp://server/health",
                "Health Status",
                "Current health status of the server",
                "application/json",
                this::provideHealthStatus
        ));

        registerResource(new ResourceDefinition(
                "mcp://server/metrics",
                "Metrics Summary",
                "Current metrics snapshot",
                "application/json",
                this::provideMetricsSnapshot
        ));

        registerResource(new ResourceDefinition(
                "mcp://config/features",
                "Feature Flags",
                "Current feature flag configuration",
                "application/json",
                this::provideFeatureFlags
        ));

        log.info("Registered {} built-in resources", resourceDefinitions.size());
    }

    public void registerResource(ResourceDefinition definition) {
        resourceDefinitions.put(definition.uri(), definition);
        resourceSuppliers.put(definition.uri(), definition.supplier());
        log.debug("Registered resource: {}", definition.uri());
    }

    public List<ResourceDefinition> getAllResourceDefinitions() {
        return new ArrayList<>(resourceDefinitions.values());
    }

    public JsonNode readResource(String uri) {
        Supplier<JsonNode> supplier = resourceSuppliers.get(uri);
        if (supplier == null) {
            throw new ResourceNotFoundException("Resource not found: " + uri);
        }

        return Observation.createNotStarted("mcp.resource.read", observationRegistry)
                .lowCardinalityKeyValue("resource_uri", uri)
                .observe(supplier::get);
    }

    public void subscribe(String uri) {
        subscriptions.computeIfAbsent(uri, k -> new ArrayList<>()).add(uri);
        log.debug("Subscribed to resource: {}", uri);
    }

    public void unsubscribe(String uri) {
        subscriptions.remove(uri);
        log.debug("Unsubscribed from resource: {}", uri);
    }

    public void notifySubscribers(String uri) {
        List<String> subs = subscriptions.get(uri);
        if (subs != null) {
            log.debug("Notifying {} subscribers of resource change: {}", subs.size(), uri);
        }
    }

    private JsonNode provideServerInfo() {
        ObjectNode info = objectMapper.createObjectNode();
        info.put("name", properties.name());
        info.put("version", properties.version());
        info.put("description", properties.description());
        info.put("protocolVersion", properties.protocol().minProtocolVersion());
        info.put("uptime", java.time.Duration.between(java.time.Instant.EPOCH, Instant.now()).toString());
        return info;
    }

    private JsonNode provideHealthStatus() {
        ObjectNode health = objectMapper.createObjectNode();
        health.put("status", "UP");
        health.put("timestamp", Instant.now().toString());
        health.put("checks", objectMapper.createArrayNode()
                .add(objectMapper.createObjectNode().put("name", "mcp-protocol").put("status", "UP"))
                .add(objectMapper.createObjectNode().put("name", "tools").put("status", "UP"))
                .add(objectMapper.createObjectNode().put("name", "resources").put("status", "UP"))
        );
        return health;
    }

    private JsonNode provideMetricsSnapshot() {
        ObjectNode metrics = objectMapper.createObjectNode();
        metrics.put("timestamp", Instant.now().toString());
        metrics.put("activeSessions", 0);
        metrics.put("toolsRegistered", resourceDefinitions.size());
        metrics.put("resourcesRegistered", resourceDefinitions.size());
        return metrics;
    }

    private JsonNode provideFeatureFlags() {
        ObjectNode flags = objectMapper.createObjectNode();
        flags.put("streamingEnabled", properties.protocol().enableStreaming());
        flags.put("toolValidationEnabled", properties.tools().enableToolValidation());
        flags.put("resourceCachingEnabled", properties.resources().enableResourceCaching());
        flags.put("promptTemplatingEnabled", properties.prompts().enablePromptTemplating());
        flags.put("rateLimitingEnabled", properties.rateLimit().enabled());
        flags.put("authEnabled", properties.auth().enabled());
        return flags;
    }

    public record ResourceDefinition(
            String uri,
            String name,
            String description,
            String mimeType,
            Supplier<JsonNode> supplier
    ) {}

    public static class ResourceNotFoundException extends RuntimeException {
        public ResourceNotFoundException(String message) {
            super(message);
        }
    }
}