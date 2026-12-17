package com.example.mcp.integration;

import com.example.mcp.McpServerApplication;
import com.example.mcp.server.McpProtocolHandler;
import com.example.mcp.tool.ToolRegistry;
import com.example.mcp.resource.ResourceRegistry;
import com.example.mcp.prompt.PromptRegistry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = McpServerApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpServerIntegrationTest {

    @Autowired
    private McpProtocolHandler protocolHandler;

    @Autowired
    private ToolRegistry toolRegistry;

    @Autowired
    private ResourceRegistry resourceRegistry;

    @Autowired
    private PromptRegistry promptRegistry;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void contextLoads() {
        assertThat(protocolHandler).isNotNull();
        assertThat(toolRegistry).isNotNull();
        assertThat(resourceRegistry).isNotNull();
        assertThat(promptRegistry).isNotNull();
    }

    @Test
    void shouldHandleInitializeRequest() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 1)
                .put("method", "initialize")
                .set("params", objectMapper.createObjectNode());

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("jsonrpc").asText()).isEqualTo("2.0");
        assertThat(response.path("id").asInt()).isEqualTo(1);
        assertThat(response.path("result")).isNotNull();
        assertThat(response.path("result").path("protocolVersion")).isNotNull();
        assertThat(response.path("result").path("capabilities")).isNotNull();
        assertThat(response.path("result").path("serverInfo").path("name").asText()).isEqualTo("mcp-server-boilerplate");
    }

    @Test
    void shouldListTools() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 2)
                .put("method", "tools/list")
                .set("params", objectMapper.createObjectNode());

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("result").path("tools")).isArray();
        assertThat(response.path("result").path("tools").size()).isGreaterThan(0);
    }

    @Test
    void shouldCallEchoTool() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 3)
                .put("method", "tools/call")
                .set("params", objectMapper.createObjectNode()
                        .put("name", "echo")
                        .set("arguments", objectMapper.createObjectNode().put("message", "test")));

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("result")).isNotNull();
        assertThat(response.path("result").path("isError").asBoolean()).isFalse();
        assertThat(response.path("result").path("content").get(0).path("text").path("echo").asText()).isEqualTo("test");
    }

    @Test
    void shouldListResources() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 4)
                .put("method", "resources/list")
                .set("params", objectMapper.createObjectNode());

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("result").path("resources")).isArray();
        assertThat(response.path("result").path("resources").size()).isGreaterThan(0);
    }

    @Test
    void shouldReadResource() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 5)
                .put("method", "resources/read")
                .set("params", objectMapper.createObjectNode().put("uri", "mcp://server/info"));

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("result")).isNotNull();
        assertThat(response.path("result").path("name").asText()).isEqualTo("mcp-server-boilerplate");
    }

    @Test
    void shouldListPrompts() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 6)
                .put("method", "prompts/list")
                .set("params", objectMapper.createObjectNode());

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("result").path("prompts")).isArray();
        assertThat(response.path("result").path("prompts").size()).isGreaterThan(0);
    }

    @Test
    void shouldRenderPrompt() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 7)
                .put("method", "prompts/get")
                .set("params", objectMapper.createObjectNode()
                        .put("name", "code_review")
                        .set("arguments", objectMapper.createObjectNode().put("code", "test")));

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("result")).isNotNull();
        assertThat(response.path("result").path("messages")).isArray();
    }

    @Test
    void shouldHandlePing() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 8)
                .put("method", "ping")
                .set("params", objectMapper.createObjectNode());

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("result").path("timestamp")).isNotNull();
    }

    @Test
    void shouldReturnErrorForUnknownMethod() throws Exception {
        JsonNode request = objectMapper.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 9)
                .put("method", "unknown/method")
                .set("params", objectMapper.createObjectNode());

        JsonNode response = protocolHandler.processRequest(request, "test-session");

        assertThat(response.path("error")).isNotNull();
        assertThat(response.path("error").path("code").asInt()).isEqualTo(-32601);
    }
}// Test: add integration test for MCP protocol handler
