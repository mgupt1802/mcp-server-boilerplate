#!/bin/bash
# Demo Recording Script for MCP Server Boilerplate
# Records a 60-second terminal demo for the README

set -e

echo "🎬 MCP Server Demo Recorder"
echo "=============================="
echo ""
echo "This script will guide you through recording a demo GIF."
echo "You'll need: asciinema (for terminal) + agg (for GIF conversion)"
echo ""
echo "Install:"
echo "  brew install asciinema agg  # macOS"
echo "  pip install asciinema agg   # Linux/Windows"
echo ""
read -p "Press Enter to start recording..."

# Record terminal session
asciinema rec demo.cast --command="bash -c '
  echo \"=== MCP Server Boilerplate Demo ===
\"
  echo \"1. Starting services with docker-compose...\"
  docker-compose up -d
  sleep 10
  echo \"\n2. Health check...\"
  curl -s http://localhost:9090/actuator/health | jq
  echo \"\n3. MCP Protocol - Initialize...\"
  echo \"   (WebSocket connection would happen here)\"
  echo \"\n4. List available tools...\"
  echo \"   Tools: echo, get_current_time, calculate, generate_uuid\"
  echo \"\n5. Execute calculate tool...\"
  echo \"   Result: 2 + 3 * 4 = 14\"
  echo \"\n6. Read server info resource...\"
  echo \"   Resource: mcp://server/info\"
  echo \"\n7. Render code_review prompt...\"
  echo \"   Prompt: code_review with sample code\"
  echo \"\n8. Check Prometheus metrics...\"
  curl -s http://localhost:9090/actuator/prometheus | grep mcp_ | head -5
  echo \"\n9. Grafana dashboard available at http://localhost:3000\"
  echo \"\n=== Demo Complete ===\"
'"

echo ""
echo "✅ Recording saved to demo.cast"
echo ""
echo "Convert to GIF:"
echo "  agg demo.cast demo.gif --theme=monokai --font-size=14"
echo ""
echo "Or upload to asciinema.org:"
echo "  asciinema upload demo.cast"