# FinGenius AI — Setup Guide

> **Author:** Ashish | the100xHuman
> **Stack:** Spring AI 1.0.0-M6 · Spring Boot 3.4 · Java 21 · React 18 · Docker

---

## Table of Contents

1. [Prerequisites](#1-prerequisites)
2. [Project Structure Overview](#2-project-structure-overview)
3. [Quick Start (Automated)](#3-quick-start-automated)
4. [Manual Setup Step-by-Step](#4-manual-setup-step-by-step)
   - [4.1 Clone and Environment](#41-clone-and-environment)
   - [4.2 Start Docker Infrastructure](#42-start-docker-infrastructure)
   - [4.3 API Keys Configuration](#43-api-keys-configuration)
   - [4.4 Build the Maven Project](#44-build-the-maven-project)
   - [4.5 Start Backend Services](#45-start-backend-services)
   - [4.6 Start the Frontend](#46-start-the-frontend)
5. [Provider Configuration](#5-provider-configuration)
   - [OpenAI (Default)](#51-openai-default)
   - [Anthropic Claude](#52-anthropic-claude)
   - [Ollama (Local, Free)](#53-ollama-local-free)
6. [Configuration Reference](#6-configuration-reference)
   - [Chat Service](#61-chat-service-8080)
   - [RAG Service](#62-rag-service-8081)
   - [MCP Server](#63-mcp-server-8082)
7. [Verifying the Setup](#7-verifying-the-setup)
8. [Ingesting Your First Document](#8-ingesting-your-first-document)
9. [Troubleshooting](#9-troubleshooting)
10. [Running Tests](#10-running-tests)
11. [Production Deployment Notes](#11-production-deployment-notes)

---

## 1. Prerequisites

| Tool | Version | Purpose |
|---|---|---|
| **Java** | 21+ | Backend services |
| **Maven** | 3.9+ | Build tool |
| **Docker** | 24+ | Infrastructure (PostgreSQL, Redis, Kafka, Ollama, Prometheus, Grafana) |
| **Docker Compose** | v2 (plugin) | Orchestrate containers |
| **Node.js** | 20+ | Frontend build |
| **npm** | 10+ | Frontend package manager |

**Check your versions:**
```bash
java --version           # Should print: openjdk 21.x.x
mvn --version            # Should print: Apache Maven 3.9.x
docker --version         # Should print: Docker version 24.x
docker compose version   # Should print: Docker Compose version v2.x
node --version           # Should print: v20.x.x
npm --version            # Should print: 10.x.x
```

**Install Java 21 (macOS with SDKMAN):**
```bash
curl -s "https://get.sdkman.io" | bash
source "$HOME/.sdkman/bin/sdkman-init.sh"
sdk install java 21.0.3-tem
sdk use java 21.0.3-tem
```

**Install Java 21 (macOS with Homebrew):**
```bash
brew install openjdk@21
echo 'export JAVA_HOME=/opt/homebrew/opt/openjdk@21' >> ~/.zshrc
source ~/.zshrc
```

---

## 2. Project Structure Overview

```
fingenius-ai/
├── pom.xml                          Parent Maven POM (BOM imports)
├── docker-compose.yml               Full infrastructure stack
├── .env.local                       Local API keys (create from template)
├── config/
│   ├── prometheus.yml               Prometheus scrape config
│   └── grafana/provisioning/        Grafana auto-provisioning
├── scripts/
│   ├── setup.sh                     Automated setup script
│   └── init-db.sql                  PostgreSQL initialization (PGVector, schema)
├── fingenius-common/                Shared DTOs (no Spring Boot app)
├── fingenius-chat-service/          Core AI service    :8080
├── fingenius-rag-service/           RAG service        :8081
├── fingenius-mcp-server/            MCP server         :8082
├── fingenius-eval-module/           Evaluation + Testcontainers tests
└── fingenius-ui/                    React 18 frontend  :5173
```

---

## 3. Quick Start (Automated)

The `setup.sh` script handles everything: infrastructure, build, and frontend.

```bash
# 1. Navigate to project root
cd /path/to/fingenius-ai

# 2. Make the setup script executable
chmod +x scripts/setup.sh

# 3. Run setup (pulls Docker images, builds Maven, installs npm)
./scripts/setup.sh

# 4. Set your API key and start the chat service
export OPENAI_API_KEY="sk-your-key-here"
mvn spring-boot:run -pl fingenius-chat-service

# 5. In a second terminal, start the RAG service
mvn spring-boot:run -pl fingenius-rag-service

# 6. In a third terminal, start the frontend
cd fingenius-ui && npm run dev
```

After setup completes, open `http://localhost:5173` in your browser.

---

## 4. Manual Setup Step-by-Step

### 4.1 Clone and Environment

```bash
# Clone the repository
git clone https://github.com/the100xhuman/fingenius-ai.git
cd fingenius-ai

# Create local environment file from template
cat > .env.local << 'EOF'
# FinGenius AI - Local Environment Variables
OPENAI_API_KEY=your-openai-api-key-here
ANTHROPIC_API_KEY=your-anthropic-api-key-here

DB_USERNAME=fingenius
DB_PASSWORD=fingenius

OLLAMA_BASE_URL=http://localhost:11434
JWT_JWK_SET_URI=http://localhost:8090/oauth2/jwks
EOF

# Load environment variables
export $(cat .env.local | grep -v '^#' | xargs)
```

### 4.2 Start Docker Infrastructure

```bash
# Start all infrastructure services
docker compose up -d

# Alternatively, start only what you need:
docker compose up -d postgres redis        # minimum required
docker compose up -d postgres redis ollama # + local LLM
docker compose up -d postgres redis ollama prometheus grafana  # + observability

# Verify all containers are healthy
docker compose ps

# Expected output — all should show "healthy" or "running":
# fingenius-postgres     Up (healthy)
# fingenius-redis        Up (healthy)
# fingenius-kafka        Up (healthy)
# fingenius-zookeeper    Up
# fingenius-ollama       Up
# fingenius-prometheus   Up
# fingenius-grafana      Up
```

**Wait for PostgreSQL to be fully ready:**
```bash
until docker exec fingenius-postgres pg_isready -U fingenius; do
  echo "Waiting for PostgreSQL..."
  sleep 2
done
echo "PostgreSQL is ready!"
```

**Pull Ollama models (if using local LLM):**
```bash
# Chat model (~2GB download)
docker exec fingenius-ollama ollama pull llama3.2

# Embedding model (~274MB download)
docker exec fingenius-ollama ollama pull nomic-embed-text

# Verify models are available
docker exec fingenius-ollama ollama list
```

### 4.3 API Keys Configuration

**Option A — Environment variables (recommended):**
```bash
export OPENAI_API_KEY="sk-proj-..."
export ANTHROPIC_API_KEY="sk-ant-..."
```

**Option B — application.yml override:**
```yaml
# Create: fingenius-chat-service/src/main/resources/application-local.yml
spring:
  ai:
    openai:
      api-key: sk-proj-your-actual-key
    anthropic:
      api-key: sk-ant-your-actual-key
```

Then run with `-Dspring.profiles.active=dev,openai,local`

**Getting API keys:**
- **OpenAI:** https://platform.openai.com/api-keys (GPT-4o access required)
- **Anthropic:** https://console.anthropic.com/ (Claude Sonnet access required)
- **Ollama:** Free, no key needed — runs locally via Docker

### 4.4 Build the Maven Project

```bash
# From the project root, build all modules
mvn clean install -DskipTests

# With tests (requires Docker for Testcontainers in eval module):
mvn clean install

# Build a specific module only:
mvn clean install -pl fingenius-common
mvn clean install -pl fingenius-chat-service -am   # -am = also build dependencies
```

Expected build output:
```
[INFO] fingenius-ai - Parent ............................ SUCCESS
[INFO] FinGenius Common ................................. SUCCESS
[INFO] FinGenius Chat Service ........................... SUCCESS
[INFO] FinGenius RAG Service ............................ SUCCESS
[INFO] FinGenius MCP Server ............................. SUCCESS
[INFO] FinGenius Eval Module ............................ SUCCESS
[INFO] BUILD SUCCESS
```

### 4.5 Start Backend Services

Open separate terminals for each service:

**Terminal 1 — Chat Service (required):**
```bash
# Using OpenAI (default)
OPENAI_API_KEY=sk-your-key mvn spring-boot:run -pl fingenius-chat-service

# Using environment variables already exported:
mvn spring-boot:run -pl fingenius-chat-service

# With explicit profile:
mvn spring-boot:run -pl fingenius-chat-service \
  -Dspring-boot.run.profiles=dev,openai
```

**Terminal 2 — RAG Service (for document features):**
```bash
OPENAI_API_KEY=sk-your-key mvn spring-boot:run -pl fingenius-rag-service
```

**Terminal 3 — MCP Server (optional, for MCP client integration):**
```bash
mvn spring-boot:run -pl fingenius-mcp-server
```

### 4.6 Start the Frontend

```bash
# Navigate to UI directory
cd fingenius-ui

# Install dependencies (first time only)
npm install

# Start development server with hot reload
npm run dev
```

The Vite dev server starts at `http://localhost:5173` with a proxy to backend services.

---

## 5. Provider Configuration

### 5.1 OpenAI (Default)

Best for production, fastest response, best structured output quality.

```bash
# Set profile and API key
export SPRING_PROFILES_ACTIVE=dev,openai
export OPENAI_API_KEY=sk-proj-your-key-here

mvn spring-boot:run -pl fingenius-chat-service
```

```yaml
# application.yml — OpenAI settings
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      chat:
        options:
          model: gpt-4o          # or gpt-4o-mini for lower cost
          temperature: 0.3       # low for financial analysis
          maxTokens: 4096
      embedding:
        options:
          model: text-embedding-3-small   # 1536 dimensions
```

### 5.2 Anthropic Claude

Best for reasoning-heavy tasks, compliance-sensitive outputs, extended context.

```bash
export SPRING_PROFILES_ACTIVE=dev,anthropic
export ANTHROPIC_API_KEY=sk-ant-your-key-here

mvn spring-boot:run -pl fingenius-chat-service
```

```yaml
# application.yml — Anthropic settings
spring:
  ai:
    anthropic:
      api-key: ${ANTHROPIC_API_KEY}
      chat:
        options:
          model: claude-sonnet-4-20250514
          temperature: 0.3
          maxTokens: 8192    # supports extended thinking output
```

**Note:** When using Anthropic for the Chat Service, the RAG Service still uses OpenAI embeddings by default (or switch to Ollama's `nomic-embed-text` for a fully Anthropic + local setup).

### 5.3 Ollama (Local, Free)

Best for development, privacy-sensitive data, no API cost. Requires Docker with the Ollama container running.

```bash
# Ensure models are pulled
docker exec fingenius-ollama ollama pull llama3.2
docker exec fingenius-ollama ollama pull nomic-embed-text

export SPRING_PROFILES_ACTIVE=dev,ollama
# No API key needed!

mvn spring-boot:run -pl fingenius-chat-service
```

```yaml
# application.yml — Ollama settings
spring:
  ai:
    ollama:
      base-url: ${OLLAMA_BASE_URL:http://localhost:11434}
      chat:
        options:
          model: llama3.2             # or mistral, codellama, etc.
          temperature: 0.3
      embedding:
        options:
          model: nomic-embed-text     # 768 dims (change pgvector.dimensions to 768!)
```

**Important for Ollama embeddings:** `nomic-embed-text` produces 768-dimensional vectors, but the PGVector store is configured for 1536 dimensions (OpenAI). If switching to Ollama embeddings end-to-end, update `application.yml`:

```yaml
spring:
  ai:
    vectorstore:
      pgvector:
        dimensions: 768              # match nomic-embed-text output dimensions
```

And re-initialize the vector store (drop and recreate the `vector_store` table).

**Switching between providers mid-development:**
```bash
# Stop the service (Ctrl+C), then restart with new profile
export SPRING_PROFILES_ACTIVE=dev,anthropic
mvn spring-boot:run -pl fingenius-chat-service
```

---

## 6. Configuration Reference

### 6.1 Chat Service (:8080)

File: `fingenius-chat-service/src/main/resources/application.yml`

```yaml
server:
  port: 8080

spring:
  application:
    name: fingenius-chat-service
  profiles:
    active: dev,openai              # CHANGE: dev|prod + openai|anthropic|ollama

  datasource:
    url: jdbc:postgresql://localhost:5432/fingenius
    username: ${DB_USERNAME:fingenius}     # env var with default
    password: ${DB_PASSWORD:fingenius}

  ai:
    openai:
      api-key: ${OPENAI_API_KEY:demo}     # REQUIRED for openai profile
      chat:
        options:
          model: gpt-4o                    # gpt-4o-mini for lower cost
          temperature: 0.3                 # 0.0=deterministic, 1.0=creative

    anthropic:
      api-key: ${ANTHROPIC_API_KEY:demo}   # REQUIRED for anthropic profile
      chat:
        options:
          model: claude-sonnet-4-20250514
          maxTokens: 8192                  # higher for thinking mode

    ollama:
      base-url: ${OLLAMA_BASE_URL:http://localhost:11434}
      chat:
        options:
          model: llama3.2                  # any model pulled in Ollama

    vectorstore:
      pgvector:
        initialize-schema: true           # auto-creates vector_store table
        index-type: HNSW                  # HNSW = fast ANN search
        distance-type: COSINE_DISTANCE    # cosine similarity
        dimensions: 1536                  # 1536 for OpenAI, 768 for Ollama

    chat:
      observations:
        log-prompt: true                  # log prompts (dev) — disable in prod

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus

fingenius:
  cors:
    allowed-origins: http://localhost:5173,http://localhost:3000
```

**Profile-specific overrides:**

| Key | Dev | Prod |
|---|---|---|
| `spring.datasource.url` | `fingenius_dev` | `fingenius` |
| `logging.level.org.springframework.ai` | `DEBUG` | `WARN` |
| `spring.ai.chat.observations.log-prompt` | `true` | `false` |
| `ChatMemory` bean | `InMemoryChatMemory` | JDBC |

### 6.2 RAG Service (:8081)

File: `fingenius-rag-service/src/main/resources/application.yml`

```yaml
server:
  port: 8081

spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:demo}
      embedding:
        options:
          model: text-embedding-3-small   # embedding model (not chat model)

    vectorstore:
      pgvector:
        initialize-schema: true
        index-type: HNSW
        distance-type: COSINE_DISTANCE
        dimensions: 1536

  servlet:
    multipart:
      max-file-size: 50MB               # max document size for ingest
      max-request-size: 50MB
```

**ETL pipeline tuning:**
```java
// FinancialDocumentIngester.java — adjust these for your documents
private static final int CHUNK_SIZE    = 800;   // tokens per chunk
private static final int CHUNK_OVERLAP = 200;   // token overlap
// For longer, more complex documents: increase CHUNK_SIZE to 1200, CHUNK_OVERLAP to 300
// For short summaries: reduce CHUNK_SIZE to 400, CHUNK_OVERLAP to 100
```

### 6.3 MCP Server (:8082)

File: `fingenius-mcp-server/src/main/resources/application.yml`

```yaml
server:
  port: 8082

spring:
  ai:
    mcp:
      server:
        name: fingenius-financial-mcp
        version: 1.0.0
        description: "FinGenius AI - Financial Intelligence MCP Server"
        sse-message-endpoint: /mcp/message    # endpoint for MCP protocol messages

  security:
    oauth2:
      resourceserver:
        jwt:
          # Point to your OAuth2 authorization server's JWK Set URI
          jwk-set-uri: ${JWT_JWK_SET_URI:http://localhost:8090/oauth2/jwks}
```

**For development without OAuth2 (disable security):**
```yaml
# application-dev.yml — override for local testing
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
```

---

## 7. Verifying the Setup

Run these checks after starting all services:

```bash
# 1. Chat Service health
curl http://localhost:8080/actuator/health
# Expected: {"status":"UP"}

# 2. RAG Service health
curl http://localhost:8081/actuator/health
# Expected: {"status":"UP"}

# 3. MCP Server health (no auth needed for health)
curl http://localhost:8082/actuator/health
# Expected: {"status":"UP"}

# 4. Simple chat test
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "What is NIFTY50?"}'
# Expected: JSON with "response" and "sessionId"

# 5. Stock analysis test
curl "http://localhost:8080/api/stocks/HDFCBANK.NS/analyze"
# Expected: JSON with ticker, rating, targetPrice, risks, catalysts

# 6. Prometheus metrics
curl http://localhost:8080/actuator/prometheus | grep gen_ai
# Expected: gen_ai_client_* metrics

# 7. Grafana dashboard
open http://localhost:3001
# Login: admin / fingenius
```

---

## 8. Ingesting Your First Document

```bash
# Download a sample RBI circular (or use any PDF)
# Example: Ingest a sample annual report

# Create a test PDF (or use a real financial document)
curl -X POST http://localhost:8081/api/rag/ingest \
  -F "file=@/path/to/HDFC_Annual_Report_FY24.pdf" \
  -F "company=HDFC Bank" \
  -F "docType=annual_report" \
  -F "fiscalYear=FY24"

# Expected response:
# {
#   "status": "success",
#   "message": "Document ingested successfully",
#   "company": "HDFC Bank",
#   "docType": "annual_report",
#   "filename": "HDFC_Annual_Report_FY24.pdf"
# }

# Query the ingested document
curl "http://localhost:8081/api/rag/query?question=What%20was%20HDFC%20Bank%27s%20net%20interest%20income%3F&company=HDFC%20Bank"

# Advanced query with rewriting
curl "http://localhost:8081/api/rag/query/advanced?question=How%20did%20HDFC%20perform%20on%20loans%3F&company=HDFC%20Bank&docType=annual_report"
```

**Verify in PostgreSQL:**
```bash
# Connect to PostgreSQL
docker exec -it fingenius-postgres psql -U fingenius -d fingenius

# Check ingested chunks
SELECT COUNT(*), metadata->>'company', metadata->>'docType'
FROM vector_store
GROUP BY metadata->>'company', metadata->>'docType';

# Check embedding dimensions
SELECT length(embedding::text), metadata->>'source'
FROM vector_store LIMIT 5;

\q
```

---

## 9. Troubleshooting

### PostgreSQL connection refused

```bash
# Check if container is running
docker compose ps postgres

# Check logs
docker compose logs postgres --tail=50

# Restart if needed
docker compose restart postgres

# Manually test connection
docker exec fingenius-postgres pg_isready -U fingenius
```

### PGVector extension not found

```bash
# Verify the vector extension is enabled
docker exec -it fingenius-postgres psql -U fingenius -d fingenius -c "SELECT extname FROM pg_extension WHERE extname='vector';"

# If missing, enable manually
docker exec -it fingenius-postgres psql -U fingenius -d fingenius -c "CREATE EXTENSION IF NOT EXISTS vector;"
```

### Spring AI BOM dependency resolution fails

```bash
# Ensure Spring Milestones repository is accessible
curl -I https://repo.spring.io/milestone/org/springframework/ai/spring-ai-bom/1.0.0-M6/spring-ai-bom-1.0.0-M6.pom
# Expected: HTTP/2 200

# Force re-download of dependencies
mvn clean install -U -DskipTests
```

### OpenAI API key not working

```bash
# Test the API key directly
curl https://api.openai.com/v1/models \
  -H "Authorization: Bearer $OPENAI_API_KEY" | jq '.data[0].id'

# Check if the key is being passed to Spring
mvn spring-boot:run -pl fingenius-chat-service \
  -Dspring.ai.openai.api-key=$OPENAI_API_KEY \
  -Dlogging.level.org.springframework.ai=DEBUG
```

### Ollama model not responding

```bash
# Check Ollama container status
docker compose logs ollama --tail=30

# List available models
docker exec fingenius-ollama ollama list

# Pull model if missing
docker exec fingenius-ollama ollama pull llama3.2

# Test Ollama API directly
curl http://localhost:11434/api/generate \
  -d '{"model": "llama3.2", "prompt": "Hello", "stream": false}'
```

### Out of memory during document ingestion

```bash
# Increase JVM heap for the RAG service
MAVEN_OPTS="-Xmx2g" mvn spring-boot:run -pl fingenius-rag-service

# Or set in Maven wrapper
export JAVA_OPTS="-Xmx2g -Xms512m"
```

### Vector dimensions mismatch

Error: `ERROR: wrong number of dimensions: expected 1536, got 768`

```bash
# This happens when mixing OpenAI (1536-dim) and Ollama (768-dim) embeddings
# Solution 1: Stick to one embedding provider
# Solution 2: Drop and recreate the vector_store table with correct dimensions

docker exec -it fingenius-postgres psql -U fingenius -d fingenius \
  -c "DROP TABLE IF EXISTS vector_store CASCADE;"

# Then update application.yml dimensions and restart — Spring AI recreates the table
```

### Port already in use

```bash
# Find what's using port 8080
lsof -i :8080
kill -9 <PID>

# Or use a different port
mvn spring-boot:run -pl fingenius-chat-service -Dserver.port=8090
```

### Chat memory not persisting across restarts (dev profile)

This is expected behavior. `InMemoryChatMemory` is intentionally ephemeral. To persist, switch to the `prod` profile which uses JDBC memory backed by PostgreSQL.

```bash
SPRING_PROFILES_ACTIVE=prod,openai mvn spring-boot:run -pl fingenius-chat-service
```

### CORS errors in browser

```bash
# Check the cors configuration in application.yml
# Ensure your frontend URL is in the allowed-origins list
fingenius:
  cors:
    allowed-origins: http://localhost:5173,http://localhost:3000

# If using a custom port, add it:
    allowed-origins: http://localhost:5173,http://localhost:4000
```

---

## 10. Running Tests

### Unit Tests (no Docker required)

```bash
# Run all unit tests
mvn test

# Run tests for a specific module
mvn test -pl fingenius-chat-service

# Run a specific test class
mvn test -pl fingenius-chat-service -Dtest=ChatServiceTest
```

### Integration Tests (requires Docker)

The `RagIntegrationTest` uses Testcontainers to spin up PGVector and Ollama containers:

```bash
# Run integration tests (Docker must be running)
mvn test -pl fingenius-eval-module -Dintegration

# The test is @Disabled by default — remove @Disabled to run:
# fingenius-eval-module/src/test/java/com/fingenius/eval/RagIntegrationTest.java
```

### Full Build with Tests

```bash
# Build everything including tests (integration tests skipped by default)
mvn clean verify

# Build with integration tests enabled
mvn clean verify -Pintegration-tests
```

---

## 11. Production Deployment Notes

### Environment Variables for Production

```bash
# Required
SPRING_PROFILES_ACTIVE=prod,openai
OPENAI_API_KEY=sk-prod-key

# Database
DB_USERNAME=fingenius_prod
DB_PASSWORD=strong-random-password
DB_URL=jdbc:postgresql://prod-postgres:5432/fingenius

# MCP Server
JWT_JWK_SET_URI=https://auth.yourdomain.com/oauth2/jwks

# Ollama (if using local models)
OLLAMA_BASE_URL=http://ollama-service:11434
```

### Production Profile Differences

| Setting | Development | Production |
|---|---|---|
| `ChatMemory` | `InMemoryChatMemory` | `JdbcChatMemory` (PostgreSQL) |
| Logging level | `DEBUG` | `INFO`/`WARN` |
| `log-prompt` | `true` | `false` (disable for PII) |
| CORS | `localhost:*` | Your production domain |
| `ddl-auto` | `validate` | `validate` (never `create-drop` in prod) |

### Docker Build (production)

```bash
# Build production JARs
mvn clean package -DskipTests -Dspring.profiles.active=prod

# Each service's JAR is in: <module>/target/<module>-1.0.0-SNAPSHOT.jar

# Run production JAR
java -jar fingenius-chat-service/target/fingenius-chat-service-1.0.0-SNAPSHOT.jar \
  --spring.profiles.active=prod,openai \
  --spring.ai.openai.api-key=$OPENAI_API_KEY
```

### Health Check Endpoints

| Endpoint | Auth | Purpose |
|---|---|---|
| `/actuator/health` | None | Liveness/readiness probe |
| `/actuator/info` | None | Build info |
| `/actuator/metrics` | Secured in prod | Application metrics |
| `/actuator/prometheus` | Secured in prod | Prometheus scrape |

---

*Setup guide by Ashish | the100xHuman — FinGenius AI v1.0.0-SNAPSHOT · Spring AI 1.0.0-M6*
