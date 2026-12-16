package com.example.mcp.prompt;

import com.example.mcp.config.McpServerProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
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
public class PromptRegistry {

    private static final Logger log = LoggerFactory.getLogger(PromptRegistry.class);

    private final McpServerProperties properties;
    private final ObjectMapper objectMapper;
    private final ObservationRegistry observationRegistry;

    private final Map<String, PromptDefinition> promptDefinitions = new ConcurrentHashMap<>();
    private final Map<String, Function<JsonNode, JsonNode>> promptRenderers = new ConcurrentHashMap<>();

    public PromptRegistry(
            McpServerProperties properties,
            ObjectMapper objectMapper,
            ObservationRegistry observationRegistry) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.observationRegistry = observationRegistry;
    }

    @PostConstruct
    public void registerBuiltInPrompts() {
        registerPrompt(new PromptDefinition(
                "code_review",
                "Code Review Assistant",
                "Provides structured code review feedback",
                List.of(
                        new PromptArgument("code", "The code to review", true),
                        new PromptArgument("language", "Programming language", false),
                        new PromptArgument("focus", "Review focus area (security, performance, style)", false)
                ),
                this::renderCodeReviewPrompt
        ));

        registerPrompt(new PromptDefinition(
                "debug_assistant",
                "Debug Assistant",
                "Helps debug issues by asking clarifying questions",
                List.of(
                        new PromptArgument("error", "Error message or stack trace", true),
                        new PromptArgument("context", "Code context or description", false),
                        new PromptArgument("language", "Programming language", false)
                ),
                this::renderDebugPrompt
        ));

        registerPrompt(new PromptDefinition(
                "generate_tests",
                "Test Generator",
                "Generates unit tests for given code",
                List.of(
                        new PromptArgument("code", "Code to generate tests for", true),
                        new PromptArgument("framework", "Test framework (junit, pytest, jest)", false),
                        new PromptArgument("coverage", "Target coverage areas", false)
                ),
                this::renderTestGenerationPrompt
        ));

        registerPrompt(new PromptDefinition(
                "api_design",
                "API Design Assistant",
                "Helps design RESTful APIs with best practices",
                List.of(
                        new PromptArgument("requirements", "API requirements", true),
                        new PromptArgument("style", "API style (rest, graphql, grpc)", false),
                        new PromptArgument("auth", "Authentication method", false)
                ),
                this::renderApiDesignPrompt
        ));

        registerPrompt(new PromptDefinition(
                "k8s_troubleshoot",
                "Kubernetes Troubleshooting",
                "Guides through Kubernetes issue diagnosis",
                List.of(
                        new PromptArgument("symptoms", "Observed symptoms", true),
                        new PromptArgument("resources", "Involved resources (pods, services, etc.)", false),
                        new PromptArgument("events", "Recent events or logs", false)
                ),
                this::renderK8sTroubleshootPrompt
        ));

        log.info("Registered {} built-in prompts", promptDefinitions.size());
    }

    public void registerPrompt(PromptDefinition definition) {
        promptDefinitions.put(definition.name(), definition);
        promptRenderers.put(definition.name(), definition.renderer());
        log.debug("Registered prompt: {}", definition.name());
    }

    public List<PromptDefinition> getAllPromptDefinitions() {
        return new ArrayList<>(promptDefinitions.values());
    }

    public JsonNode renderPrompt(String name, JsonNode arguments) {
        Function<JsonNode, JsonNode> renderer = promptRenderers.get(name);
        if (renderer == null) {
            throw new PromptNotFoundException("Prompt not found: " + name);
        }

        return Observation.createNotStarted("mcp.prompt.render", observationRegistry)
                .lowCardinalityKeyValue("prompt_name", name)
                .observe(() -> renderer.apply(arguments));
    }

    private JsonNode renderCodeReviewPrompt(JsonNode args) {
        String code = args.path("code").asText("");
        String language = args.path("language").asText("java");
        String focus = args.path("focus").asText("general");

        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", "Code review for " + language + " code (focus: " + focus + ")");
        ArrayNode messages = result.putArray("messages");

        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", "You are an expert code reviewer. Provide constructive, actionable feedback focusing on " + focus + " aspects.");

        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", "Please review this " + language + " code:\n\n```" + language + "\n" + code + "\n```\n\nFocus areas: " + focus);

        return result;
    }

    private JsonNode renderDebugPrompt(JsonNode args) {
        String error = args.path("error").asText("");
        String context = args.path("context").asText("");
        String language = args.path("language").asText("java");

        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", "Debug assistance for " + language + " error");
        ArrayNode messages = result.putArray("messages");

        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", "You are a debugging expert. Ask clarifying questions to help identify the root cause. Provide hypotheses and suggested fixes.");

        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", "Error:\n```\n" + error + "\n```\n\nContext:\n" + context + "\n\nLanguage: " + language);

        return result;
    }

    private JsonNode renderTestGenerationPrompt(JsonNode args) {
        String code = args.path("code").asText("");
        String framework = args.path("framework").asText("junit");
        String coverage = args.path("coverage").asText("unit, edge cases");

        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", "Generate " + framework + " tests for code");
        ArrayNode messages = result.putArray("messages");

        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", "You are a test generation expert. Generate comprehensive " + framework + " tests covering: " + coverage + ". Include edge cases, error paths, and mocks where appropriate.");

        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", "Generate tests for this code:\n\n```\n" + code + "\n```");

        return result;
    }

    private JsonNode renderApiDesignPrompt(JsonNode args) {
        String requirements = args.path("requirements").asText("");
        String style = args.path("style").asText("rest");
        String auth = args.path("auth").asText("jwt");

        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", "API design for " + style.toUpperCase() + " with " + auth + " auth");
        ArrayNode messages = result.putArray("messages");

        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", "You are an API design expert. Design a " + style.toUpperCase() + " API with " + auth + " authentication. Follow best practices: versioning, pagination, error handling, rate limiting, documentation.");

        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", "Requirements:\n" + requirements);

        return result;
    }

    private JsonNode renderK8sTroubleshootPrompt(JsonNode args) {
        String symptoms = args.path("symptoms").asText("");
        String resources = args.path("resources").asText("");
        String events = args.path("events").asText("");

        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", "Kubernetes troubleshooting guide");
        ArrayNode messages = result.putArray("messages");

        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", "You are a Kubernetes expert. Provide step-by-step troubleshooting: 1) Identify the problem, 2) Check relevant resources, 3) Analyze logs/events, 4) Suggest fixes, 5) Prevention strategies.");

        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", "Symptoms:\n" + symptoms + "\n\nResources:\n" + resources + "\n\nEvents/Logs:\n" + events);

        return result;
    }

    public record PromptDefinition(
            String name,
            String title,
            String description,
            List<PromptArgument> arguments,
            Function<JsonNode, JsonNode> renderer
    ) {}

    public record PromptArgument(
            String name,
            String description,
            boolean required
    ) {}

    public static class PromptNotFoundException extends RuntimeException {
        public PromptNotFoundException(String message) {
            super(message);
        }
    }
}