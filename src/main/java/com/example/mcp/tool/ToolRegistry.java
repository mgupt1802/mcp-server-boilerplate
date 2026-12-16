package com.example.mcp.tool;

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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@Component
public class ToolRegistry {

    private static final Logger log = LoggerFactory.getLogger(ToolRegistry.class);

    private final McpServerProperties properties;
    private final ObjectMapper objectMapper;
    private final ObservationRegistry observationRegistry;

    private final Map<String, ToolDefinition> toolDefinitions = new ConcurrentHashMap<>();
    private final Map<String, Function<JsonNode, JsonNode>> toolHandlers = new ConcurrentHashMap<>();

    public ToolRegistry(
            McpServerProperties properties,
            ObjectMapper objectMapper,
            ObservationRegistry observationRegistry) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.observationRegistry = observationRegistry;
    }

    @PostConstruct
    public void registerBuiltInTools() {
        // Echo tool schema
        ObjectNode echoSchema = objectMapper.createObjectNode();
        ObjectNode echoProps = echoSchema.putObject("properties");
        echoProps.putObject("message").put("type", "string").put("description", "Message to echo");
        echoSchema.putArray("required").add("message");

        registerTool(new ToolDefinition(
                "echo",
                "Echo back the input message",
                echoSchema,
                this::handleEcho
        ));

        registerTool(new ToolDefinition(
                "get_current_time",
                "Get the current server time in ISO 8601 format",
                objectMapper.createObjectNode(),
                this::handleGetCurrentTime
        ));

        // Calculate tool schema
        ObjectNode calcSchema = objectMapper.createObjectNode();
        ObjectNode calcProps = calcSchema.putObject("properties");
        calcProps.putObject("expression").put("type", "string").put("description", "Arithmetic expression (e.g., '2 + 3 * 4')");
        calcSchema.putArray("required").add("expression");

        registerTool(new ToolDefinition(
                "calculate",
                "Perform basic arithmetic calculations",
                calcSchema,
                this::handleCalculate
        ));

        registerTool(new ToolDefinition(
                "generate_uuid",
                "Generate a random UUID",
                objectMapper.createObjectNode(),
                this::handleGenerateUuid
        ));

        log.info("Registered {} built-in tools", toolDefinitions.size());
    }

    public void registerTool(ToolDefinition definition) {
        if (properties.tools().allowedToolNamespaces().stream()
                .noneMatch(ns -> definition.name().startsWith(ns + "."))) {
            log.warn("Tool '{}' not in allowed namespaces, skipping registration", definition.name());
            return;
        }
        toolDefinitions.put(definition.name(), definition);
        toolHandlers.put(definition.name(), definition.handler());
        log.debug("Registered tool: {}", definition.name());
    }

    public List<ToolDefinition> getAllToolDefinitions() {
        return new ArrayList<>(toolDefinitions.values());
    }

    public JsonNode executeTool(String toolName, JsonNode arguments) {
        Function<JsonNode, JsonNode> handler = toolHandlers.get(toolName);
        if (handler == null) {
            throw new ToolNotFoundException("Tool not found: " + toolName);
        }

        return Observation.createNotStarted("mcp.tool.execute", observationRegistry)
                .lowCardinalityKeyValue("tool_name", toolName)
                .observe(() -> {
                    log.debug("Executing tool: {} with args: {}", toolName, arguments);
                    return handler.apply(arguments);
                });
    }

    private JsonNode handleEcho(JsonNode args) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("echo", args.path("message").asText());
        result.put("timestamp", java.time.Instant.now().toString());
        return createToolResult(result);
    }

    private JsonNode handleGetCurrentTime(JsonNode args) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("currentTime", java.time.Instant.now().toString());
        result.put("timezone", java.time.ZoneId.systemDefault().toString());
        return createToolResult(result);
    }

    private JsonNode handleCalculate(JsonNode args) {
        String expression = args.path("expression").asText();
        try {
            ObjectNode result = objectMapper.createObjectNode();
            result.put("expression", expression);
            result.put("result", evaluateExpression(expression));
            return createToolResult(result);
        } catch (Exception e) {
            ObjectNode error = objectMapper.createObjectNode();
            error.put("error", "Invalid expression: " + e.getMessage());
            return createToolResult(error, true);
        }
    }

    private JsonNode handleGenerateUuid(JsonNode args) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("uuid", java.util.UUID.randomUUID().toString());
        return createToolResult(result);
    }

    private JsonNode createToolResult(JsonNode content) {
        return createToolResult(content, false);
    }

    private JsonNode createToolResult(JsonNode content, boolean isError) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("isError", isError);
        result.set("content", objectMapper.createArrayNode().add(
                objectMapper.createObjectNode()
                        .put("type", "text")
                        .set("text", content)
        ));
        return result;
    }

    private double evaluateExpression(String expression) {
        return new Object() {
            int pos = -1, ch;

            void nextChar() {
                ch = (++pos < expression.length()) ? expression.charAt(pos) : -1;
            }

            boolean eat(int charToEat) {
                while (ch == ' ') nextChar();
                if (ch == charToEat) {
                    nextChar();
                    return true;
                }
                return false;
            }

            double parse() {
                nextChar();
                double x = parseExpression();
                if (pos < expression.length()) throw new RuntimeException("Unexpected: " + (char) ch);
                return x;
            }

            double parseExpression() {
                double x = parseTerm();
                for (; ; ) {
                    if (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }

            double parseTerm() {
                double x = parseFactor();
                for (; ; ) {
                    if (eat('*')) x *= parseFactor();
                    else if (eat('/')) x /= parseFactor();
                    else return x;
                }
            }

            double parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();
                double x;
                int startPos = pos;
                if (eat('(')) {
                    x = parseExpression();
                    if (!eat(')')) throw new RuntimeException("Missing ')'");
                } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                    while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                    x = Double.parseDouble(expression.substring(startPos, pos));
                } else {
                    throw new RuntimeException("Unexpected: " + (char) ch);
                }
                return x;
            }
        }.parse();
    }

    public record ToolDefinition(
            String name,
            String description,
            JsonNode inputSchema,
            Function<JsonNode, JsonNode> handler
    ) {}

    public static class ToolNotFoundException extends RuntimeException {
        public ToolNotFoundException(String message) {
            super(message);
        }
    }
}