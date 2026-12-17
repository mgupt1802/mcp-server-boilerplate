# MCP Server Boilerplate

> **Production-ready Model Context Protocol (MCP) Server** built with Spring Boot 3.3, Java 21, Kubernetes, and full observability stack.

[![CI](https://github.com/guptamohit004/mcp-server-boilerplate/actions/workflows/ci.yml/badge.svg)](https://github.com/guptamohit004/mcp-server-boilerplate/actions/workflows/ci.yml)
[![Security Scan](https://github.com/guptamohit004/mcp-server-boilerplate/actions/workflows/ci.yml/badge.svg?branch=main&label=Security)](https://github.com/guptamohit004/mcp-server-boilerplate/actions/workflows/ci.yml)
[![Docker Image](https://img.shields.io/badge/docker-ghcr.io%2Fguptamohit004%2Fmcp--server--boilerplate-blue)](https://github.com/guptamohit004/mcp-server-boilerplate/pkgs/container/mcp-server-boilerplate)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

---

## 🎯 What This Solves

Startups need **AI agents that can actually do things** — call APIs, query databases, run calculations, trigger workflows. The Model Context Protocol (MCP) is the emerging standard for connecting LLMs to tools and data. This boilerplate gives you a **production-grade MCP server** in minutes, not weeks.

### Perfect For
- **AI agent platforms** needing tool execution infrastructure
- **Developer tooling companies** building MCP integrations
- **Enterprise teams** adding AI capabilities to existing systems
- **Freelancers/consultants** delivering MCP projects to clients

---

## ✨ Features

| Category | Features |
|----------|----------|
| **MCP Protocol** | Full JSON-RPC 2.0 over WebSocket, tools/resources/prompts, streaming, sessions |
| **Built-in Tools** | `echo`, `get_current_time`, `calculate`, `generate_uuid` — extensible registry |
| **Built-in Resources** | Server info, health, metrics, feature flags — subscribe to changes |
| **Built-in Prompts** | Code review, debug assistant, test generation, API design, K8s troubleshooting |
| **Security** | JWT + API key auth, CORS, rate limiting, input validation |
| **Observability** | Prometheus metrics, Zipkin tracing, structured JSON logging, health probes |
| **Resilience** | Resilience4j circuit breakers, retries, timeouts, bulkheads |
| **Deployment** | Docker multi-stage, K8s (Deployment, HPA, ConfigMap, RBAC), Helm-ready |
| **CI/CD** | GitHub Actions: lint, test, security scan, SonarQube, multi-arch Docker, SBOM |
| **Testing** | Unit, integration, contract tests with Testcontainers |

---

## 🏗 Architecture

```
┌─────────────────────────────────────────────────────────────────┐
                        MCP Client (Claude, etc.)
└─────────────────────────────┬───────────────────────────────────┘
                              │ WebSocket / JSON-RPC 2.0
                              ▼
┌─────────────────────────────────────────────────────────────────┐
                     MCP Protocol Handler
         ┌─────────────┬─────────────┬─────────────┬────────────┐
         ▼             ▼             ▼             ▼            ▼
    Tool Registry  Resource      Prompt       Auth         Observability
                   Registry      Registry     (JWT/API)    (Metrics/Traces)
         │             │             │             │            │
         ▼             ▼             ▼             ▼            ▼
    ┌──────────────────────────────────────────────────────────┐
    │              Spring Boot 3.3 / Java 21                   │
    │  WebFlux • Actuator • Security • AI • Kafka • R2DBC      │
    └──────────────────────────────────────────────────────────┘
                              │
         ┌────────────────────┼────────────────────┐
         ▼                    ▼                    ▼
    PostgreSQL            Apache Kafka         Zipkin/Prometheus
    (R2DBC)               (Events)             (Observability)
```

---

## 🚀 Quick Start

### Prerequisites
- Java 21+
- Docker & Docker Compose
- Gradle 8.5+ (or use wrapper)

### Local Development

```bash
# Clone and enter
git clone https://github.com/guptamohit004/mcp-server-boilerplate.git
cd mcp-server-boilerplate

# Start all services (Postgres, Kafka, Zipkin, Prometheus, Grafana, MCP Server)
docker-compose up -d

# View logs
docker-compose logs -f mcp-server

# Test MCP endpoint
curl http://localhost:9090/actuator/health
```

### Run with Gradle (no Docker)

```bash
./gradlew bootRun --args='--spring.profiles.active=development'
```

---

## 📦 Deployment

### Kubernetes (Production)

```bash
# Apply base configs
kubectl apply -f kubernetes/base/

# Or use Kustomize for environments
kubectl apply -k kubernetes/overlays/production/
```

### Docker Image

```bash
# Build locally
docker build -t mcp-server-boilerplate .

# Or pull from GHCR
docker pull ghcr.io/guptamohit004/mcp-server-boilerplate:latest
```

### Environment Variables

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `SPRING_PROFILES_ACTIVE` | No | `production` | Spring profile |
| `MCP_SERVER_AUTH_ENABLED` | No | `true` | Enable auth |
| `MCP_SERVER_AUTH_JWT_SECRET` | **Yes** | — | JWT signing secret |
| `SPRING_DATA_R2DBC_URL` | No | — | Postgres connection |
| `SPRING_AI_OPENAI_API_KEY` | No | — | OpenAI API key |
| `OBSERVABILITY_TRACING_ZIPKINENDPOINT` | No | `http://zipkin:9411` | Zipkin endpoint |

---

## 🔧 Extending the Server

### Add a Custom Tool

```java
@Component
public class MyCustomTools {

    @Autowired
    public MyCustomTools(ToolRegistry toolRegistry, ObjectMapper mapper) {
        toolRegistry.registerTool(new ToolRegistry.ToolDefinition(
            "custom.my_tool",
            "Description of what this tool does",
            mapper.createObjectNode().putObject("properties")
                .putObject("input").put("type", "string")
                .endObject()
                .putArray("required").add("input"),
            this::handleMyTool
        ));
    }

    private JsonNode handleMyTool(JsonNode args) {
        String input = args.path("input").asText();
        ObjectNode result = mapper.createObjectNode();
        result.put("output", "Processed: " + input);
        return createToolResult(result);
    }
}
```

### Add a Custom Resource

```java
@Component
public class MyCustomResources {

    @Autowired
    public MyCustomResources(ResourceRegistry registry) {
        registry.registerResource(new ResourceRegistry.ResourceDefinition(
            "mcp://custom/my-data",
            "My Custom Data",
            "Description",
            "application/json",
            this::provideData
        ));
    }

    private JsonNode provideData() {
        return mapper.createObjectNode().put("key", "value");
    }
}
```

---

## 📊 Observability

| Tool | Endpoint | Purpose |
|------|----------|---------|
| **Health** | `GET /actuator/health` | Liveness/readiness probes |
| **Metrics** | `GET /actuator/prometheus` | Prometheus scrape target |
| **Info** | `GET /actuator/info` | Build/git info |
| **Zipkin** | `http://zipkin:9411` | Distributed tracing UI |
| **Grafana** | `http://localhost:3000` | Dashboards (admin/admin) |

### Key Metrics
- `mcp.tool.execute.duration` — Tool execution latency
- `mcp.resource.read.duration` — Resource read latency
- `mcp.prompt.render.duration` — Prompt rendering latency
- `mcp.session.active` — Active WebSocket sessions
- `http.server.requests` — HTTP request rates/errors

---

## 🧪 Testing

```bash
# Unit tests
./gradlew test

# Integration tests (requires Docker)
./gradlew integrationTest

# All tests + coverage
./gradlew test integrationTest jacocoTestReport

# View coverage report
open build/reports/jacoco/test/html/index.html
```

---

## 🔒 Security

- **JWT Authentication** — RS256/HS256, configurable issuer/audience/expiry
- **API Keys** — Simple header-based auth for service-to-service
- **Rate Limiting** — Token bucket per client (configurable)
- **Input Validation** — JSON schema validation on all tool calls
- **CORS** — Configurable allowed origins
- **Security Headers** — Helmet-equivalent via Spring Security
- **Dependency Scanning** — OWASP Dependency Check + Trivy in CI

---

## 📁 Project Structure

```
mcp-server-boilerplate/
├── src/
│   ├── main/java/com/example/mcp/
│   │   ├── config/          # Configuration properties
│   │   ├── server/          # MCP protocol handler
│   │   ├── tool/            # Tool registry & built-ins
│   │   ├── resource/        # Resource registry & built-ins
│   │   ├── prompt/          # Prompt registry & built-ins
│   │   ├── security/        # JWT & API key filters
│   │   └── observability/   # Metrics, tracing, logging
│   └── test/                # Unit & integration tests
├── kubernetes/
│   ├── base/                # K8s manifests (Deployment, Service, HPA, ConfigMap, RBAC)
│   └── overlays/            # Dev/Prod Kustomize overlays
├── docker/                  # Prometheus/Grafana configs
├── .github/workflows/       # CI/CD pipeline
├── Dockerfile               # Multi-stage build
├── docker-compose.yml       # Local dev stack
└── build.gradle.kts         # Gradle build script
```

---

## 🎬 Demo

### Quick Start Demo
```bash
# 1. Start all services (Postgres, Kafka, Zipkin, Prometheus, Grafana, MCP Server)
docker-compose up -d

# 2. Verify health
curl http://localhost:9090/actuator/health/liveness

# 3. View Prometheus metrics
curl http://localhost:9090/actuator/prometheus | grep mcp_

# 4. Open Grafana Dashboard
open http://localhost:3000  # admin/admin

# 5. Open Zipkin Traces
open http://localhost:9411
```

### Record Your Own Demo
```bash
# Using asciinema (recommended)
npm install -g asciinema agg
asciinema rec demo.cast
# ... run the demo commands above ...
agg demo.cast docs/demo.gif --theme=monokai --font-size=14
```

*See [scripts/record-demo.sh](scripts/record-demo.sh) for automated demo recording.*

---

## 🤝 Contributing

1. Fork the repo
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit changes (`git commit -m 'Add amazing feature'`)
4. Push to branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## 📄 License

MIT License — see [LICENSE](LICENSE) for details.

---

## 🙋 Author

**Mohit Gupta** — Software Engineer Lead | AI/LLM, Backend & Cloud

- [LinkedIn](https://linkedin.com/in/guptamohit004)
- [GitHub](https://github.com/guptamohit004)
- [Portfolio](https://portfolio-gamma.vercel.app)

---

## ⭐ Star This Repo

If this boilerplate saves you time, please star it — helps others discover it!## Deployment

```bash
docker-compose up -d
kubectl apply -k kubernetes/overlays/production/
```
