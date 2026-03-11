# FinGenius AI

**AI-Powered Financial Intelligence Platform** — A comprehensive Spring AI 1.1 portfolio project covering every major Spring AI topic.

> Built with **Spring AI 1.0.0-M6** | **Spring Boot 3.4.1** | **Java 21** | **React 18 + Tailwind**
> Author: Ashish · the100xHuman · March 2026

---

## Spring AI Topics Covered

| Topic | Module | Status |
|---|---|---|
| ChatClient & ChatModel API | chat-service | ✅ |
| Multi-provider config (OpenAI, Anthropic, Ollama) | chat-service | ✅ |
| Prompt Templates (ST4) | chat-service | ✅ |
| Structured Output (`.entity()`, `ParameterizedTypeReference`) | chat-service | ✅ |
| Tool / Function Calling | chat-service | ✅ |
| Advisors API (built-in + custom) | chat-service | ✅ |
| Chat Memory (InMemory, JDBC) | chat-service | ✅ |
| RAG — Simple `QuestionAnswerAdvisor` | rag-service | ✅ |
| RAG — Modular `RetrievalAugmentationAdvisor` | rag-service | ✅ |
| ETL Pipeline (TikaReader → Splitter → VectorStore) | rag-service | ✅ |
| Metadata Filtering | rag-service | ✅ |
| PGVector + Embedding Models | rag-service | ✅ |
| Model Context Protocol (MCP) Server | mcp-server | ✅ |
| MCP Security (OAuth2 + `@PreAuthorize`) | mcp-server | ✅ |
| Observability (Micrometer + Prometheus) | all services | ✅ |
| Model Evaluation (`RelevancyEvaluator`) | eval-module | ✅ |
| Reasoning / Thinking Mode (Anthropic) | chat-service | ✅ |
| Image Model Integration | chat-service | ✅ (config) |
| Guardrails (`SafeGuardAdvisor`) | chat-service | ✅ |
| Testing (Unit + Testcontainers) | all modules | ✅ |

---

## Architecture

```
fingenius-ai/
├── fingenius-common/          Shared DTOs, utilities (StockAnalysis, StockQuote, Portfolio...)
├── fingenius-chat-service/    Core AI chat engine                          :8080
│   ├── config/                Multi-provider ChatModel (OpenAI, Anthropic, Ollama)
│   ├── advisor/               ComplianceGuardrailAdvisor, PromptInjectionDefenseAdvisor
│   ├── tool/                  StockPriceTools (@Tool, @ToolParam)
│   ├── prompt/                FinancialPromptTemplates (ST4 PromptTemplate)
│   ├── service/               FinancialChatService (sync + streaming + structured)
│   └── controller/            ChatController (REST + SSE)
├── fingenius-rag-service/     Document ingestion & RAG queries             :8081
│   ├── etl/                   FinancialDocumentIngester (Tika → Splitter → PGVector)
│   ├── service/               RagQueryService (Simple + Modular RAG)
│   └── controller/            RagController (upload + query endpoints)
├── fingenius-mcp-server/      MCP server (Tools, Resources, Prompts)       :8082
│   ├── tools/                 FinancialMcpTools, FinancialMcpResources
│   ├── config/                McpSecurityConfig (OAuth2 JWT)
│   └── application.yml        MCP server configuration
├── fingenius-eval-module/     Model evaluation & benchmarking
│   ├── evaluator/             RagEvaluationService (Relevancy, Faithfulness)
│   └── test/                  RagIntegrationTest (Testcontainers)
├── fingenius-ui/              React 18 + Tailwind frontend                 :5173
│   ├── pages/                 ChatPage, ResearchPage, PortfolioPage, DocumentsPage
│   ├── components/            ChatMessage, Layout
│   ├── services/api.ts        Axios API client + SSE streaming
│   └── store/chatStore.ts     Zustand state management
├── docker-compose.yml         PostgreSQL+PGVector, Redis, Kafka, Ollama, Prometheus, Grafana
├── config/prometheus.yml      Metrics scraping config
└── scripts/setup.sh           One-command project setup
```

---

## Quick Start

### ⚡ Demo Mode (No Docker needed — runs locally in seconds)

**Prerequisites:** Java 21+, Maven 3.9+, Node.js 20+, an OpenAI API key

```bash
# 1. Clone and build
git clone <repo-url>
cd fingenius-ai
mvn package -DskipTests

# 2. Start Chat Service (demo profile — no DB/PGVector required)
export OPENAI_API_KEY=your-openai-api-key
java -jar fingenius-chat-service/target/fingenius-chat-service-*.jar \
     --spring.profiles.active=demo,openai
# → http://localhost:8080

# 3. Start Frontend
cd fingenius-ui && npm install && npm run dev
# → http://localhost:5173
```

> **Demo profile** excludes PostgreSQL, PGVector, Anthropic, and Ollama auto-configurations.
> Chat memory uses in-memory storage. RAG and MCP features require full setup below.

---

### 🐳 Full Setup (Docker Compose)

**Prerequisites:** Java 21+, Maven 3.9+, Docker Desktop, Node.js 20+

### 1. Start infrastructure
```bash
docker compose up -d postgres redis kafka ollama
```

### 2. Set API keys
```bash
export OPENAI_API_KEY=your-key-here
# OR use Ollama for free local models (no API key needed)
```

### 3. Start Chat Service
```bash
# With OpenAI (cloud)
mvn spring-boot:run -pl fingenius-chat-service -Dspring-boot.run.profiles=dev,openai

# OR with Ollama (local, free)
mvn spring-boot:run -pl fingenius-chat-service -Dspring-boot.run.profiles=dev,ollama
```

### 4. Start RAG Service
```bash
mvn spring-boot:run -pl fingenius-rag-service
```

### 5. Start Frontend
```bash
cd fingenius-ui
npm install
npm run dev
# → http://localhost:5173
```

### 6. (Optional) Start MCP Server
```bash
mvn spring-boot:run -pl fingenius-mcp-server
# → http://localhost:8082/mcp
```

---

## Key Spring AI Patterns Demonstrated

### 1. ChatClient with Full Advisor Chain
```java
ChatClient.builder(chatModel)
    .defaultSystem(FINANCIAL_SYSTEM_PROMPT)
    .defaultAdvisors(
        new PromptInjectionDefenseAdvisor(),    // input sanitization
        MessageChatMemoryAdvisor.builder(chatMemory).build(),
        QuestionAnswerAdvisor.builder(vectorStore).build(),
        new ComplianceGuardrailAdvisor(),       // SEBI disclaimers
        new SimpleLoggerAdvisor()
    ).build();
```

### 2. Streaming Chat
```java
Flux<String> stream = chatClient.prompt()
    .user(message)
    .advisors(a -> a.param(
        AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, sessionId))
    .tools(stockPriceTools)
    .stream().content();
```

### 3. Structured Output
```java
StockAnalysis analysis = chatClient.prompt()
    .user("Analyze HDFC Bank for a moderate-risk investor")
    .call().entity(StockAnalysis.class);

List<StockAnalysis> comparison = chatClient.prompt()
    .user("Compare TCS, Infosys, Wipro")
    .call().entity(new ParameterizedTypeReference<List<StockAnalysis>>() {});
```

### 4. Tool Calling
```java
@Tool(description = "Get current stock price for NSE/BSE listed company")
public StockQuote getStockPrice(@ToolParam(description = "Ticker, e.g. HDFCBANK.NS") String ticker) {
    return marketDataService.getQuote(ticker);
}
```

### 5. Modular RAG with Query Rewriting
```java
RetrievalAugmentationAdvisor.builder()
    .queryTransformers(RewriteQueryTransformer.builder()
        .chatClientBuilder(chatClientBuilder).build())
    .documentRetriever(VectorStoreDocumentRetriever.builder()
        .similarityThreshold(0.50).vectorStore(vectorStore).build())
    .build();
```

### 6. ETL Pipeline
```java
// Extract
TikaDocumentReader reader = new TikaDocumentReader(resource);
// Transform
TokenTextSplitter splitter = new TokenTextSplitter(800, 200, 5, 10000, true);
// Load
vectorStore.add(enrichedChunks);
```

---

## API Reference

### Chat Service (:8080)

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/chat` | Synchronous chat |
| POST | `/api/chat/stream` | SSE streaming chat |
| GET | `/api/stocks/{ticker}/analyze` | Structured stock analysis |
| GET | `/api/stocks/compare?tickers=...` | Multi-stock comparison |
| GET | `/api/portfolio/{userId}/review` | AI portfolio review |

### RAG Service (:8081)

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/rag/ingest` | Upload + ingest document |
| GET | `/api/rag/query` | Simple RAG query |
| GET | `/api/rag/query/advanced` | Modular RAG + query rewriting |
| GET | `/api/rag/compare` | Cross-company comparison |

### MCP Server (:8082)

Exposes financial tools via the **Model Context Protocol** (SSE transport).
Connect Claude Desktop or any MCP client to `http://localhost:8082/mcp`.

---

## Tech Stack

| Layer | Technology |
|---|---|
| AI Framework | Spring AI 1.1 |
| Backend | Spring Boot 3.4, Java 21 |
| LLM Providers | OpenAI GPT-4o, Anthropic Claude, Ollama |
| Vector Store | PGVector (PostgreSQL) |
| Embedding | text-embedding-3-small / nomic-embed-text |
| Document Ingestion | Apache Tika |
| Security | Spring Security, OAuth2 JWT |
| Messaging | Apache Kafka |
| Cache | Redis |
| Observability | Micrometer, Prometheus, Grafana |
| Frontend | React 18, TypeScript, Tailwind CSS, Recharts |
| Testing | JUnit 5, Mockito, Testcontainers |
| Build | Maven (multi-module) |
| Containers | Docker, Docker Compose |

---

## Disclaimer

This project is for educational and portfolio demonstration purposes only. Nothing in this application constitutes financial advice. Always consult a SEBI-registered investment advisor before making investment decisions.
