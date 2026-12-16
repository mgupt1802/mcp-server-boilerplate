package com.example.mcp.resource;

import com.example.mcp.config.McpServerProperties;
import com.example.mcp.config.McpServerProperties.McpResourcesProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResourceRegistryTest {

    @Mock
    private McpServerProperties properties;

    @Mock
    private McpResourcesProperties resourcesProperties;

    private ResourceRegistry resourceRegistry;
    private ObjectMapper objectMapper;
    private ObservationRegistry observationRegistry;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        observationRegistry = ObservationRegistry.NOOP;

        when(properties.resources()).thenReturn(resourcesProperties);
        when(resourcesProperties.enableResourceCaching()).thenReturn(true);
        when(resourcesProperties.cacheTtl()).thenReturn(java.time.Duration.ofSeconds(300));
        when(resourcesProperties.maxResourcesPerRequest()).thenReturn(100);
        when(resourcesProperties.resourceReadTimeout()).thenReturn(java.time.Duration.ofSeconds(10));

        resourceRegistry = new ResourceRegistry(properties, objectMapper, observationRegistry);
    }

    @Test
    void shouldRegisterBuiltInResources() {
        List<ResourceRegistry.ResourceDefinition> resources = resourceRegistry.getAllResourceDefinitions();

        assertThat(resources).hasSize(4);
        assertThat(resources).extracting(ResourceRegistry.ResourceDefinition::uri)
                .containsExactlyInAnyOrder(
                        "mcp://server/info",
                        "mcp://server/health",
                        "mcp://server/metrics",
                        "mcp://config/features"
                );
    }

    @Test
    void shouldReadServerInfoResource() {
        JsonNode result = resourceRegistry.readResource("mcp://server/info");

        assertThat(result.path("name")).isEqualTo("mcp-server-boilerplate");
        assertThat(result.path("version")).isEqualTo("1.0.0");
        assertThat(result.path("protocolVersion")).isNotNull();
    }

    @Test
    void shouldReadHealthResource() {
        JsonNode result = resourceRegistry.readResource("mcp://server/health");

        assertThat(result.path("status").asText()).isEqualTo("UP");
        assertThat(result.path("checks")).isArray();
    }

    @Test
    void shouldReadMetricsResource() {
        JsonNode result = resourceRegistry.readResource("mcp://server/metrics");

        assertThat(result.path("timestamp")).isNotNull();
        assertThat(result.path("toolsRegistered")).isNotNull();
    }

    @Test
    void shouldReadFeatureFlagsResource() {
        JsonNode result = resourceRegistry.readResource("mcp://config/features");

        assertThat(result.path("streamingEnabled")).isEqualTo(true);
        assertThat(result.path("toolValidationEnabled")).isEqualTo(true);
    }

    @Test
    void shouldThrowExceptionForUnknownResource() {
        assertThatThrownBy(() -> resourceRegistry.readResource("mcp://unknown/resource"))
                .isInstanceOf(ResourceRegistry.ResourceNotFoundException.class)
                .hasMessageContaining("Resource not found");
    }

    @Test
    void shouldHandleSubscriptions() {
        resourceRegistry.subscribe("mcp://server/health");
        resourceRegistry.subscribe("mcp://server/health");

        // Just verify no exception thrown
        resourceRegistry.unsubscribe("mcp://server/health");
    }
}