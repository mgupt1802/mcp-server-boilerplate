package com.example.mcp.prompt;

import com.example.mcp.config.McpServerProperties;
import com.example.mcp.config.McpServerProperties.McpPromptsProperties;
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
class PromptRegistryTest {

    @Mock
    private McpServerProperties properties;

    @Mock
    private McpPromptsProperties promptsProperties;

    private PromptRegistry promptRegistry;
    private ObjectMapper objectMapper;
    private ObservationRegistry observationRegistry;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        observationRegistry = ObservationRegistry.NOOP;

        when(properties.prompts()).thenReturn(promptsProperties);
        when(promptsProperties.enablePromptTemplating()).thenReturn(true);
        when(promptsProperties.maxPromptsPerRequest()).thenReturn(20);
        when(promptsProperties.promptRenderTimeout()).thenReturn(java.time.Duration.ofSeconds(30));

        promptRegistry = new PromptRegistry(properties, objectMapper, observationRegistry);
    }

    @Test
    void shouldRegisterBuiltInPrompts() {
        List<PromptRegistry.PromptDefinition> prompts = promptRegistry.getAllPromptDefinitions();

        assertThat(prompts).hasSize(5);
        assertThat(prompts).extracting(PromptRegistry.PromptDefinition::name)
                .containsExactlyInAnyOrder("code_review", "debug_assistant", "generate_tests", "api_design", "k8s_troubleshoot");
    }

    @Test
    void shouldRenderCodeReviewPrompt() {
        JsonNode args = objectMapper.createObjectNode()
                .put("code", "public void foo() {}")
                .put("language", "java")
                .put("focus", "security");

        JsonNode result = promptRegistry.renderPrompt("code_review", args);

        assertThat(result.path("description")).contains("code review");
        assertThat(result.path("messages")).isArray();
        assertThat(result.path("messages").size()).isEqualTo(2);
        assertThat(result.path("messages").get(0).path("role").asText()).isEqualTo("system");
        assertThat(result.path("messages").get(1).path("role").asText()).isEqualTo("user");
        assertThat(result.path("messages").get(1).path("content").asText()).contains("public void foo() {}");
    }

    @Test
    void shouldRenderDebugPrompt() {
        JsonNode args = objectMapper.createObjectNode()
                .put("error", "NullPointerException at line 10")
                .put("context", "User service")
                .put("language", "java");

        JsonNode result = promptRegistry.renderPrompt("debug_assistant", args);

        assertThat(result.path("description")).contains("Debug assistance");
        assertThat(result.path("messages")).isArray();
        assertThat(result.path("messages").get(1).path("content").asText()).contains("NullPointerException");
    }

    @Test
    void shouldRenderTestGenerationPrompt() {
        JsonNode args = objectMapper.createObjectNode()
                .put("code", "public int add(int a, int b) { return a + b; }")
                .put("framework", "junit")
                .put("coverage", "unit, edge cases");

        JsonNode result = promptRegistry.renderPrompt("generate_tests", args);

        assertThat(result.path("description")).contains("Generate junit tests");
        assertThat(result.path("messages").get(1).path("content").asText()).contains("add");
    }

    @Test
    void shouldRenderApiDesignPrompt() {
        JsonNode args = objectMapper.createObjectNode()
                .put("requirements", "CRUD for users")
                .put("style", "rest")
                .put("auth", "jwt");

        JsonNode result = promptRegistry.renderPrompt("api_design", args);

        assertThat(result.path("description")).contains("API design");
        assertThat(result.path("messages").get(1).path("content").asText()).contains("CRUD for users");
    }

    @Test
    void shouldRenderK8sTroubleshootPrompt() {
        JsonNode args = objectMapper.createObjectNode()
                .put("symptoms", "Pod CrashLoopBackOff")
                .put("resources", "pods, deployments")
                .put("events", "OOMKilled");

        JsonNode result = promptRegistry.renderPrompt("k8s_troubleshoot", args);

        assertThat(result.path("description")).contains("Kubernetes troubleshooting");
        assertThat(result.path("messages").get(1).path("content").asText()).contains("CrashLoopBackOff");
    }

    @Test
    void shouldThrowExceptionForUnknownPrompt() {
        JsonNode args = objectMapper.createObjectNode();

        assertThatThrownBy(() -> promptRegistry.renderPrompt("unknown_prompt", args))
                .isInstanceOf(PromptRegistry.PromptNotFoundException.class)
                .hasMessageContaining("Prompt not found");
    }
}