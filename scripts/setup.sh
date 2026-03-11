#!/bin/bash
# FinGenius AI - Quick Setup Script
# Usage: chmod +x scripts/setup.sh && ./scripts/setup.sh

set -e

echo "============================================"
echo "  FinGenius AI - Setup Script"
echo "  Spring AI 1.1 | Spring Boot 3.4 | Java 21"
echo "============================================"
echo ""

# Check prerequisites
check_cmd() {
  if ! command -v "$1" &> /dev/null; then
    echo "ERROR: $1 is required but not installed."
    exit 1
  fi
}

check_cmd java
check_cmd mvn
check_cmd docker
check_cmd node
check_cmd npm

echo "✓ All prerequisites found"
echo ""

# Check Java 21
JAVA_VERSION=$(java -version 2>&1 | head -n 1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ "$JAVA_VERSION" -lt 21 ]; then
  echo "ERROR: Java 21+ required. Found: Java $JAVA_VERSION"
  exit 1
fi
echo "✓ Java $JAVA_VERSION"

# Start infrastructure
echo ""
echo "→ Starting Docker infrastructure (PG, Redis, Kafka, Ollama)..."
docker compose up -d postgres redis kafka ollama prometheus grafana
echo "✓ Infrastructure started"

# Wait for PostgreSQL
echo ""
echo "→ Waiting for PostgreSQL to be ready..."
until docker exec fingenius-postgres pg_isready -U fingenius 2>/dev/null; do
  sleep 2
done
echo "✓ PostgreSQL ready"

# Pull Ollama models (local LLM support)
echo ""
echo "→ Pulling Ollama models (this may take a few minutes)..."
docker exec fingenius-ollama ollama pull llama3.2 2>/dev/null || echo "  (Skipping llama3.2 - will use cloud models)"
docker exec fingenius-ollama ollama pull nomic-embed-text 2>/dev/null || echo "  (Skipping nomic-embed-text)"

# Build Java backend
echo ""
echo "→ Building Maven multi-module project..."
mvn clean install -DskipTests -q
echo "✓ Build complete"

# Install frontend
echo ""
echo "→ Installing frontend dependencies..."
cd fingenius-ui && npm install --silent
cd ..
echo "✓ Frontend ready"

# Create .env.local if not exists
if [ ! -f ".env.local" ]; then
  cat > .env.local << 'ENV'
# FinGenius AI - Local Environment Variables
# Copy this file and fill in your API keys

OPENAI_API_KEY=your-openai-api-key-here
ANTHROPIC_API_KEY=your-anthropic-api-key-here

DB_USERNAME=fingenius
DB_PASSWORD=fingenius
DB_URL=jdbc:postgresql://localhost:5432/fingenius

OLLAMA_BASE_URL=http://localhost:11434

JWT_JWK_SET_URI=http://localhost:8090/oauth2/jwks
ENV
  echo "✓ Created .env.local — please fill in your API keys"
fi

echo ""
echo "============================================"
echo "  Setup Complete!"
echo "============================================"
echo ""
echo "Start services:"
echo "  Backend (Chat):    SPRING_AI_OPENAI_API_KEY=<key> mvn spring-boot:run -pl fingenius-chat-service"
echo "  Backend (RAG):     mvn spring-boot:run -pl fingenius-rag-service"
echo "  Backend (MCP):     mvn spring-boot:run -pl fingenius-mcp-server"
echo "  Frontend:          cd fingenius-ui && npm run dev"
echo ""
echo "URLs:"
echo "  Frontend:   http://localhost:5173"
echo "  Chat API:   http://localhost:8080"
echo "  RAG API:    http://localhost:8081"
echo "  MCP Server: http://localhost:8082"
echo "  Grafana:    http://localhost:3001  (admin / fingenius)"
echo "  Prometheus: http://localhost:9090"
echo ""
