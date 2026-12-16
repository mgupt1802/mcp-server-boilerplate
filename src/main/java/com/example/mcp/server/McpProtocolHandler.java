package com.example.mcp.server;

import com.example.mcp.config.McpServerProperties;
import com.example.mcp.tool.ToolRegistry;
import com.example.mcp.resource.ResourceRegistry;
import com.example.mcp.prompt.PromptRegistry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@Component
public class McpProtocolHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(McpProtocolHandler.class);

    private final McpServerProperties properties;
    private final ToolRegistry toolRegistry;
    private final ResourceRegistry resourceRegistry;
    private final PromptRegistry promptRegistry;
    private final ObjectMapper objectMapper;
    private final ObservationRegistry observationRegistry;

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, Function<JsonNode, JsonNode>> methodHandlers = new ConcurrentHashMap<>();

    public McpProtocolHandler(
            McpServerProperties properties,
            ToolRegistry toolRegistry,
            ResourceRegistry resourceRegistry,
            PromptRegistry promptRegistry,
            ObjectMapper objectMapper,
            ObservationRegistry observationRegistry) {
        this.properties = properties;
        this.toolRegistry = toolRegistry;
        this.resourceRegistry = resourceRegistry;
        this.promptRegistry = promptRegistry;
        this.objectMapper = objectMapper;
        this.observationRegistry = observationRegistry;
    }

    @PostConstruct
    public void init() {
        registerMethodHandlers();
    }

    private void registerMethodHandlers() {
        // Initialize handlers
        methodHandlers.put("initialize", this::handleInitialize);
        methodHandlers.put("tools/list", this::handleToolsList);
        methodHandlers.put("tools/call", this::handleToolCall);
        methodHandlers.put("resources/list", this::handleResourcesList);
        methodHandlers.put("resources/read", this::handleResourceRead);
        methodHandlers.put("resources/subscribe", this::handleResourceSubscribe);
        methodHandlers.put("resources/unsubscribe", this::handleResourceUnsubscribe);
        methodHandlers.put("prompts/list", this::handlePromptsList);
        methodHandlers.put("prompts/get", this::handlePromptGet);
        methodHandlers.put("ping", this::handlePing);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String sessionId = session.getId();
        sessions.put(sessionId, session);
        log.info("MCP session established: {}", sessionId);

        Observation.createNotStarted("mcp.session.established", observationRegistry)
                .lowCardinalityKeyValue("session_id", sessionId)
                .observe(() -> {});
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String sessionId = session.getId();
        String payload = message.getPayload();

        Observation.createNotStarted("mcp.request.handle", observationRegistry)
                .lowCardinalityKeyValue("session_id", sessionId)
                .observe(() -> {
                    try {
                        JsonNode request = objectMapper.readTree(payload);
                        JsonNode response = processRequest(request, sessionId);
                        sendResponse(session, response);
                    } catch (Exception e) {
                        log.error("Error processing MCP request: {}", e.getMessage(), e);
                        sendErrorResponse(session, createErrorResponse(null, -32603, "Internal error: " + e.getMessage()));
                    }
                });
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String sessionId = session.getId();
        sessions.remove(sessionId);
        log.info("MCP session closed: {} - {}", sessionId, status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        String sessionId = session.getId();
        log.error("MCP transport error for session {}: {}", sessionId, exception.getMessage(), exception);
    }

    private JsonNode processRequest(JsonNode request, String sessionId) {
        String method = request.path("method").asText();
        JsonNode params = request.path("params");
        JsonNode id = request.path("id");

        Function<JsonNode, JsonNode> handler = methodHandlers.get(method);
        if (handler == null) {
            return createErrorResponse(id, -32601, "Method not found: " + method);
        }

        try {
            return handler.apply(params);
        } catch (McpException e) {
            return createErrorResponse(id, e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("Handler error for method {}: {}", method, e.getMessage(), e);
            return createErrorResponse(id, -32603, "Internal error: " + e.getMessage());
        }
    }

    private JsonNode handleInitialize(JsonNode params) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", properties.protocol().minProtocolVersion());
        ObjectNode capabilities = result.putObject("capabilities");
        capabilities.putObject("tools").put("listChanged", true);
        capabilities.putObject("resources").put("subscribe", true).put("listChanged", true);
        capabilities.putObject("prompts").put("listChanged", true);
        result.putObject("serverInfo")
                .put("name", properties.name())
                .put("version", properties.version());
        return createSuccessResponse(null, result);
    }

    private JsonNode handleToolsList(JsonNode params) {
        ObjectNode result = objectMapper.createObjectNode();
        result.set("tools", objectMapper.valueToTree(toolRegistry.getAllToolDefinitions()));
        return createSuccessResponse(params.path("id"), result);
    }

    private JsonNode handleToolCall(JsonNode params) {
        String toolName = params.path("name").asText();
        JsonNode arguments = params.path("arguments");

        JsonNode result = toolRegistry.executeTool(toolName, arguments);
        return createSuccessResponse(params.path("id"), result);
    }

    private JsonNode handleResourcesList(JsonNode params) {
        ObjectNode result = objectMapper.createObjectNode();
        result.set("resources", objectMapper.valueToTree(resourceRegistry.getAllResourceDefinitions()));
        return createSuccessResponse(params.path("id"), result);
    }

    private JsonNode handleResourceRead(JsonNode params) {
        String uri = params.path("uri").asText();
        JsonNode result = resourceRegistry.readResource(uri);
        return createSuccessResponse(params.path("id"), result);
    }

    private JsonNode handleResourceSubscribe(JsonNode params) {
        String uri = params.path("uri").asText();
        resourceRegistry.subscribe(uri);
        return createSuccessResponse(params.path("id"), objectMapper.createObjectNode());
    }

    private JsonNode handleResourceUnsubscribe(JsonNode params) {
        String uri = params.path("uri").asText();
        resourceRegistry.unsubscribe(uri);
        return createSuccessResponse(params.path("id"), objectMapper.createObjectNode());
    }

    private JsonNode handlePromptsList(JsonNode params) {
        ObjectNode result = objectMapper.createObjectNode();
        result.set("prompts", objectMapper.valueToTree(promptRegistry.getAllPromptDefinitions()));
        return createSuccessResponse(params.path("id"), result);
    }

    private JsonNode handlePromptGet(JsonNode params) {
        String name = params.path("name").asText();
        JsonNode arguments = params.path("arguments");
        JsonNode result = promptRegistry.renderPrompt(name, arguments);
        return createSuccessResponse(params.path("id"), result);
    }

    private JsonNode handlePing(JsonNode params) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("timestamp", Instant.now().toString());
        return createSuccessResponse(params.path("id"), result);
    }

    private JsonNode createSuccessResponse(JsonNode id, JsonNode result) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id != null && !id.isNull()) {
            response.set("id", id);
        }
        response.set("result", result);
        return response;
    }

    private JsonNode createErrorResponse(JsonNode id, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id != null && !id.isNull()) {
            response.set("id", id);
        }
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return response;
    }

    private void sendResponse(WebSocketSession session, JsonNode response) {
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
        } catch (IOException e) {
            log.error("Failed to send response: {}", e.getMessage(), e);
        }
    }

    private void sendErrorResponse(WebSocketSession session, JsonNode errorResponse) {
        sendResponse(session, errorResponse);
    }

    public static class McpException extends RuntimeException {
        private final int code;

        public McpException(int code, String message) {
            super(message);
            this.code = code;
        }

        public int getCode() {
            return code;
        }
    }
}