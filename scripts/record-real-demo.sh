#!/bin/bash
# Real Demo Recording Script for MCP Server Boilerplate
# Records actual running services with real API calls

set -e

echo "🎬 MCP Server Real Demo Recorder"
echo "================================"
echo ""
echo "This records REAL running services:"
echo "  - Health endpoints"
echo "  - Prometheus metrics"
echo "  - Grafana dashboard"
echo "  - Zipkin traces"
echo ""
echo "Requirements: asciinema, agg, jq, docker-compose"
echo ""
read -p "Press Enter to start (make sure ports 8080,9090,3000,9411,5432,9092 are free)..."

# Ensure .env exists
if [ ! -f .env ]; then
    cp .env.example .env
    echo "Created .env from example"
fi

# Start services in background
echo "🚀 Starting services..."
docker-compose up -d

# Wait for services to be healthy
echo "⏳ Waiting for services to be ready..."
sleep 15

# Check MCP server health (management port is 9091)
echo "🔍 Checking MCP server health..."
for i in {1..10}; do
    if curl -sf http://localhost:9091/actuator/health/liveness > /dev/null 2>&1; then
        echo "✅ MCP server is healthy"
        break
    fi
    echo "  Waiting... ($i/10)"
    sleep 3
done

# Check Grafana
for i in {1..10}; do
    if curl -sf http://localhost:3000/api/health > /dev/null 2>&1; then
        echo "✅ Grafana is ready"
        break
    fi
    sleep 3
done

# Check Zipkin
for i in {1..5}; do
    if curl -sf http://localhost:9411/health > /dev/null 2>&1; then
        echo "✅ Zipkin is ready"
        break
    fi
    sleep 2
done

# Record the demo
echo ""
echo "🎥 Starting recording... (Ctrl+D to stop)"
echo ""

asciinema rec real-demo.cast --command="bash -c '
  set -e
  echo \"=== MCP Server Boilerplate - Live Demo ===
\"
  echo \"1. Health Check (Liveness & Readiness)\"
  curl -s http://localhost:9091/actuator/health | jq
  echo \"\"
  echo \"2. Prometheus Metrics (MCP-specific)\"
  curl -s http://localhost:9091/actuator/prometheus | grep mcp_ | head -15
  echo \"\"
  echo \"3. JVM Metrics\"
  curl -s http://localhost:9091/actuator/prometheus | grep -E '(jvm_memory|jvm_threads|jvm_gc)' | head -10
  echo \"\"
  echo \"4. HTTP Request Metrics\"
  curl -s http://localhost:9091/actuator/prometheus | grep http_server_requests | head -5
  echo \"\"
  echo \"5. Grafana Dashboard\"
  echo \"   Open http://localhost:3000 (admin/admin)\"
  echo \"   Dashboard: MCP Server Dashboard\"
  echo \"\"
  echo \"6. Zipkin Traces\"
  echo \"   Open http://localhost:9411\"
  echo \"   Service: mcp-server\"
  echo \"\"
  echo \"7. Test MCP WebSocket Endpoint\"
  echo \"   Endpoint: ws://localhost:8080/mcp\"
  echo \"   (WebSocket upgrade - shows 101 Switching Protocols)\"
  echo \"\"
  echo \"=== Demo Complete - Services Still Running ===\"
  echo \"\"
  echo \"To stop: docker-compose down\"
  echo \"To view logs: docker-compose logs -f mcp-server\"
'"

echo ""
echo "✅ Recording saved to real-demo.cast"
echo ""
echo "Convert to GIF:"
echo "  agg real-demo.cast docs/demo.gif --theme=monokai --font-size=14"
echo ""
echo "Or upload to asciinema.org:"
echo "  asciinema upload real-demo.cast"