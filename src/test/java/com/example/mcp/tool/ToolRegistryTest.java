package com.example.mcp.tool;

import com.example.mcp.config.McpServerProperties;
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
class ToolRegistryTest {

    @Mock
    private McpServerProperties properties;

    @Mock
    private McpServerProperties.McpToolsProperties toolsProperties;

    private ToolRegistry toolRegistry;
    private ObjectMapper objectMapper;
    private ObservationRegistry observationRegistry;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        observationRegistry = ObservationRegistry.NOOP;

        when(properties.tools()).thenReturn(toolsProperties);
        when(toolsProperties.allowedToolNamespaces()).thenReturn(List.of("mcp", "custom"));
        when(toolsProperties.enableToolValidation()).thenReturn(true);
        when(toolsProperties.maxToolsPerRequest()).thenReturn(50);
        when(toolsProperties.toolExecutionTimeout()).thenReturn(java.time.Duration.ofSeconds(60));

        toolRegistry = new ToolRegistry(properties, objectMapper, observationRegistry);
    }

    @Test
    void shouldRegisterBuiltInTools() {
        List<ToolRegistry.ToolDefinition> tools = toolRegistry.getAllToolDefinitions();

        assertThat(tools).hasSize(4);
        assertThat(tools).extracting(ToolRegistry.ToolDefinition::name)
                .containsExactlyInAnyOrder("echo", "get_current_time", "calculate", "generate_uuid");
    }

    @Test
    void shouldExecuteEchoTool() {
        JsonNode args = objectMapper.createObjectNode().put("message", "Hello MCP");

        JsonNode result = toolRegistry.executeTool("echo", args);

        assertThat(result.path("isError").asBoolean()).isFalse();
        assertThat(result.path("content").get(0).path("text").path("echo").asText()).isEqualTo("Hello MCP");
    }

    @Test
    void shouldExecuteGetCurrentTimeTool() {
        JsonNode args = objectMapper.createObjectNode();

        JsonNode result = toolRegistry.executeTool("get_current_time", args);

        assertThat(result.path("isError").asBoolean()).isFalse();
        assertThat(result.path("content").get(0).path("text").path("currentTime")).isNotNull();
    }

    @Test
    void shouldExecuteCalculateTool() {
        JsonNode args = objectMapper.createObjectNode().put("expression", "2 + 3 * 4");

        JsonNode result = toolRegistry.executeTool("calculate", args);

        assertThat(result.path("isError").asBoolean()).isFalse();
        assertThat(result.path("content").get(0).path("text").path("result").asDouble()).isEqualTo(14.0);
    }

    @Test
    void shouldHandleInvalidExpression() {
        JsonNode args = objectMapper.createObjectNode().put("expression", "2 + + 3");

        JsonNode result = toolRegistry.executeTool("calculate", args);

        assertThat(result.path("isError").asBoolean()).isTrue();
        assertThat(result.path("content").get(0).path("text").path("error")).isNotNull();
    }

    @Test
    void shouldExecuteGenerateUuidTool() {
        JsonNode args = objectMapper.createObjectNode();

        JsonNode result = toolRegistry.executeTool("generate_uuid", args);

        assertThat(result.path("isError").asBoolean()).isFalse();
        assertThat(result.path("content").get(0).path("text").path("uuid")).isNotNull();
    }

    @Test
    void shouldThrowExceptionForUnknownTool() {
        JsonNode args = objectMapper.createObjectNode();

        assertThatThrownBy(() -> toolRegistry.executeTool("unknown_tool", args))
                .isInstanceOf(ToolRegistry.ToolNotFoundException.class)
                .hasMessageContaining("Tool not found: unknown_tool");
    }

    @Test
    void shouldNotRegisterToolOutsideAllowedNamespaces() {
        ToolRegistry.ToolDefinition externalTool = new ToolRegistry.ToolDefinition(
                "external.unauthorized",
                "Unauthorized tool",
                objectMapper.createObjectNode(),
                args -> objectMapper.createObjectNode()
        );

        toolRegistry.registerTool(externalTool, args -> objectMapper.createObjectNode());

        List<ToolRegistry.ToolDefinition> tools = toolRegistry.getAllToolDefinitions();
        assertThat(tools).noneMatch(t -> t.name().equals("external.unauthorized"));
    }
}