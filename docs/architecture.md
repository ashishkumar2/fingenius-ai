# FinGenius AI — System Architecture

> **Author:** Ashish | the100xHuman
> **Stack:** Spring AI 1.0.0-M6 · Spring Boot 3.4 · Java 21 · React 18 · PostgreSQL/PGVector

---

## Table of Contents

1. [High-Level Architecture](#1-high-level-architecture)
2. [Module Breakdown](#2-module-breakdown)
3. [Data Flow: Conversational Chat](#3-data-flow-conversational-chat)
4. [Data Flow: RAG Pipeline (Ingest)](#4-data-flow-rag-pipeline-ingest)
5. [Data Flow: RAG Pipeline (Query)](#5-data-flow-rag-pipeline-query)
6. [Advisor Chain Internals](#6-advisor-chain-internals)
7. [MCP Server Integration](#7-mcp-server-integration)
8. [Infrastructure Topology](#8-infrastructure-topology)
9. [Database Schema](#9-database-schema)
10. [Observability Stack](#10-observability-stack)
11. [Security Architecture](#11-security-architecture)
12. [Spring Profile Strategy](#12-spring-profile-strategy)

---

## 1. High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                              FinGenius AI Platform                                   │
│                    AI-Powered Financial Intelligence for NSE/BSE                     │
└─────────────────────────────────────────────────────────────────────────────────────┘

  ┌──────────────────────────────────────┐
  │         fingenius-ui  :5173          │
  │   React 18 + TypeScript + Tailwind   │
  │   Zustand · Recharts · react-router  │
  │                                      │
  │  Pages:                              │
  │   ChatPage    PortfolioPage          │
  │   ResearchPage  DocumentsPage        │
  └──────────┬───────────────┬───────────┘
             │ REST/SSE      │ multipart/form-data
             ▼               ▼
  ┌───────────────────┐  ┌───────────────────┐     ┌──────────────────────┐
  │  fingenius-chat   │  │  fingenius-rag    │     │  fingenius-mcp       │
  │  -service  :8080  │  │  -service  :8081  │     │  -server   :8082     │
  │                   │  │                   │     │                      │
  │ ChatController    │  │ RagController     │     │ MCP Protocol (SSE)   │
  │ FinancialChat     │  │ RagQueryService   │     │ FinancialMcpTools    │
  │   Service         │  │ FinancialDocument │     │ FinancialMcpResources│
  │ StockPriceTools   │  │   Ingester        │     │ McpSecurityConfig    │
  │ Advisor Chain (5) │  │ ETL Pipeline      │     │ OAuth2 JWT Guard     │
  └────────┬──────────┘  └────────┬──────────┘     └──────────┬───────────┘
           │                      │                            │
           │ Spring AI            │ Spring AI                  │ Spring AI
           │ ChatClient           │ VectorStore                │ MCP Server
           ▼                      ▼                            ▼
  ┌─────────────────────────────────────────────────────────────────────────┐
  │                        Spring AI M6 Abstractions                        │
  │                                                                         │
  │   ChatModel ◄── OpenAI GPT-4o  /  Anthropic Claude  /  Ollama llama3  │
  │   EmbeddingModel ◄── text-embedding-3-small  /  nomic-embed-text        │
  │   VectorStore ◄── PGVector (HNSW index, cosine similarity)              │
  │   ChatMemory ◄── InMemory (dev)  /  JDBC (prod)                         │
  └─────────────────────────────────────────────────────────────────────────┘
           │                      │
           ▼                      ▼
  ┌─────────────────┐   ┌─────────────────────────────────────────────────┐
  │  External LLMs  │   │          Docker Infrastructure                  │
  │                 │   │                                                 │
  │  OpenAI API     │   │  PostgreSQL+PGVector :5432                      │
  │  Anthropic API  │   │  Redis (cache/rate-limit) :6379                 │
  │  Ollama :11434  │   │  Apache Kafka :9092                             │
  │  (local)        │   │  Prometheus :9090  Grafana :3001                │
  └─────────────────┘   └─────────────────────────────────────────────────┘
```

---

## 2. Module Breakdown

### `fingenius-common` — Shared Library

Shared between all backend modules. Contains no Spring Boot application entry point.

| Class | Type | Purpose |
|---|---|---|
| `StockAnalysis` | Java Record | Structured LLM output for stock analysis (ticker, rating, targetPrice, risks, catalysts) |
| `StockQuote` | Java Record | Real-time market quote (price, bid/ask, 52w range, PE, volume, marketCap) |
| `Portfolio` | Java Record | User portfolio with nested `Holding` records and P&L summary |
| `OrderResult` | Java Record | Order placement result (orderId, status, executedPrice) |
| `RiskReport` | Java Record | Portfolio risk scoring output |
| `ChatRequest` | Java Record | API request payload (message, sessionId, userId) |
| `FinGeniusException` | Exception | Domain-specific checked exception |
| `FinanceUtils` | Utility | Ticker normalization, P&L calculation helpers |

### `fingenius-chat-service` — Core AI Service (Port 8080)

The primary service. Handles all conversational AI, tool calling, and structured output.

| Class | Responsibility |
|---|---|
| `ChatClientConfig` | Assembles the 5-advisor `ChatClient` bean with system prompt |
| `ChatMemoryConfig` | Switches `InMemoryChatMemory` (dev) vs JDBC (prod) via `@Profile` |
| `OpenAiConfig` | `OpenAiChatModel` bean with GPT-4o options — active on `openai` profile |
| `AnthropicConfig` | `AnthropicChatModel` bean with Claude + thinking mode — active on `anthropic` profile |
| `FinancialChatService` | Core service: sync chat, streaming, structured entity, multi-stock list |
| `ChatController` | REST + SSE controller for all 5 public endpoints |
| `StockPriceTools` | `@Tool`-annotated functions: getStockPrice, getPortfolio, placeOrder, getMarketMovers, searchCompany |
| `FinancialPromptTemplates` | `PromptTemplate` (ST4) for stock analysis, portfolio review, RAG query, research |
| `PromptInjectionDefenseAdvisor` | Custom `CallAroundAdvisor` — sanitizes input, runs first (order -100) |
| `ComplianceGuardrailAdvisor` | Custom `CallAroundAdvisor` — blocks prohibited phrases, appends SEBI disclaimer (order 100) |

### `fingenius-rag-service` — Document Intelligence (Port 8081)

RAG-focused service with ETL pipeline and dual retrieval modes.

| Class | Responsibility |
|---|---|
| `FinancialDocumentIngester` | ETL pipeline: TikaDocumentReader → TokenTextSplitter → metadata enrichment → PGVector |
| `RagQueryService` | Simple RAG (QuestionAnswerAdvisor) and Modular RAG (RetrievalAugmentationAdvisor + RewriteQueryTransformer) |
| `RagController` | REST endpoints: ingest (multipart), query, query/advanced, compare |

### `fingenius-mcp-server` — Model Context Protocol Server (Port 8082)

Exposes financial tools to external MCP clients (Claude Desktop, AI agents) over the MCP protocol.

| Class | Responsibility |
|---|---|
| `FinancialMcpTools` | `@Tool`-annotated: getQuote, getHistoricalPrices, getSectorPerformance, placeOrder (TRADER role), getFinancialRatios |
| `FinancialMcpResources` | MCP Resources: NSE schema, SEBI regulation categories, financial abbreviations |
| `McpSecurityConfig` | OAuth2 JWT resource server, stateless sessions, `@PreAuthorize` method security |

### `fingenius-eval-module` — Quality Evaluation

| Class | Responsibility |
|---|---|
| `RagEvaluationService` | `RelevancyEvaluator`, faithfulness LLM judge, benchmark runner |
| `RagIntegrationTest` | Testcontainers: PGVector container + Ollama container, 3 RAG quality tests |

### `fingenius-ui` — React Frontend (Port 5173)

| File | Responsibility |
|---|---|
| `ChatPage.tsx` | SSE streaming chat with message history, Markdown rendering |
| `PortfolioPage.tsx` | Portfolio review display with Recharts visualizations |
| `ResearchPage.tsx` | Stock analysis and comparison UI |
| `DocumentsPage.tsx` | Document upload (multipart) to RAG service, query interface |
| `api.ts` | Axios client for all backend endpoints + Fetch-based SSE streaming |
| `chatStore.ts` | Zustand global store for chat state, sessions, loading states |

---

## 3. Data Flow: Conversational Chat

```
User types message in ChatPage.tsx
           │
           │ POST /api/chat  { message, sessionId }
           │ (OR POST /api/chat/stream for SSE tokens)
           ▼
  ┌─────────────────────────────┐
  │       ChatController        │
  │  resolves/generates sessionId
  └────────────┬────────────────┘
               │ chatService.chat(message, sessionId)
               ▼
  ┌─────────────────────────────────────────────────────────────────────┐
  │                    FinancialChatService                             │
  │                                                                     │
  │  chatClient.prompt()                                                │
  │    .user(message)                                                   │
  │    .advisors(a -> a.param(CHAT_MEMORY_CONVERSATION_ID_KEY, sid))   │
  │    .tools(stockPriceTools)                                          │
  │    .call()   ◄── blocking                                           │
  │    .stream() ◄── Flux<String> for SSE                               │
  └────────────────────────────┬────────────────────────────────────────┘
                               │
                               ▼
  ┌─────────────────────────────────────────────────────────────────────┐
  │                      5-Advisor Chain                                │
  │                                                                     │
  │  Order -100  PromptInjectionDefenseAdvisor                         │
  │              ├─ Regex-scan user text for injection patterns         │
  │              └─ Sanitize: replace matches with "[removed]"          │
  │                               │                                     │
  │  Order 0     MessageChatMemoryAdvisor                              │
  │              ├─ Load prior messages for this conversationId        │
  │              └─ Append to prompt context                           │
  │                               │                                     │
  │  Order 0     QuestionAnswerAdvisor                                 │
  │              ├─ Embed user question                                 │
  │              ├─ Similarity search PGVector (topK=5, threshold=0.7) │
  │              └─ Inject retrieved chunks as context                 │
  │                               │                                     │
  │  Order 100   ComplianceGuardrailAdvisor                            │
  │              ├─ PRE: block prohibited phrases                       │
  │              └─ POST: append SEBI disclaimer to response            │
  │                               │                                     │
  │  Order MAX   SimpleLoggerAdvisor                                   │
  │              └─ Log full request + response (debug)                 │
  └────────────────────────────┬────────────────────────────────────────┘
                               │
                               ▼
  ┌──────────────────────────────────────────┐
  │        ChatModel (profile-selected)      │
  │                                          │
  │  openai   profile → OpenAI GPT-4o        │
  │  anthropic profile → Anthropic Claude    │
  │  ollama   profile → Ollama llama3.2      │
  └────────────────┬─────────────────────────┘
                   │
                   │  LLM may request tool calls
                   ▼
  ┌──────────────────────────────────────────┐
  │         StockPriceTools                  │
  │                                          │
  │  getStockPrice(ticker)                   │
  │  getPortfolio(userId)                    │
  │  placeOrder(ticker, qty, side, type)     │
  │  getMarketMovers()                       │
  │  searchCompany(query)                    │
  └────────────────┬─────────────────────────┘
                   │ Tool result injected back
                   ▼
  LLM generates final response
                   │
                   ▼
  ComplianceGuardrailAdvisor post-processes → appends disclaimer
                   │
                   ▼
  ChatController returns:
    { "response": "...", "sessionId": "uuid" }   (blocking)
    text/event-stream tokens                      (streaming)
                   │
                   ▼
  React UI renders Markdown / streams tokens progressively
```

---

## 4. Data Flow: RAG Pipeline (Ingest)

```
User uploads PDF on DocumentsPage.tsx
           │
           │ POST /api/rag/ingest  (multipart/form-data)
           │   file, company, docType, fiscalYear
           ▼
  ┌─────────────────────────────┐
  │       RagController         │
  │  receives MultipartFile     │
  │  delegates to ingester      │
  └────────────┬────────────────┘
               │ ingester.ingest(resource, company, docType, fy)
               ▼
  ┌─────────────────────────────────────────────────────────────────────┐
  │                   FinancialDocumentIngester                         │
  │                                                                     │
  │  EXTRACT                                                            │
  │    TikaDocumentReader(resource)                                     │
  │    ├─ Supports: PDF, DOCX, XLSX, PPTX, HTML, TXT                   │
  │    └─ Returns List<Document> with raw text                          │
  │                    │                                                │
  │  TRANSFORM                                                          │
  │    TokenTextSplitter(chunkSize=800, overlap=200)                   │
  │    ├─ Splits into overlapping token windows                         │
  │    └─ Produces semantically coherent chunks                        │
  │                    │                                                │
  │  ENRICH (metadata per chunk)                                        │
  │    chunk.metadata["company"]    = "HDFC Bank"                      │
  │    chunk.metadata["docType"]    = "annual_report"                  │
  │    chunk.metadata["fiscalYear"] = "FY24"                           │
  │    chunk.metadata["source"]     = "HDFC_Annual_Report_FY24.pdf"    │
  │    chunk.metadata["ingestedAt"] = "2025-03-11T..."                 │
  │                    │                                                │
  │  LOAD                                                               │
  │    vectorStore.add(chunks)                                          │
  │    ├─ EmbeddingModel generates 1536-dim vectors                     │
  │    └─ PGVector stores: content + metadata (JSON) + embedding        │
  └─────────────────────────────────────────────────────────────────────┘
               │
               ▼
  PostgreSQL/PGVector
    Table: vector_store
    Columns: id (UUID), content (TEXT), metadata (JSON), embedding (vector(1536))
    Index: HNSW (cosine distance) for fast ANN search
```

---

## 5. Data Flow: RAG Pipeline (Query)

```
                    ┌─ Simple RAG ─────────────────────────────────────────┐
                    │                                                       │
  GET /api/rag/query?question=...&company=...                               │
           │                                                                │
           ▼                                                                │
  RagQueryService.queryDocument(question, company)                          │
           │                                                                │
           │  QuestionAnswerAdvisor                                         │
           │    SearchRequest(similarityThreshold=0.7, topK=5)             │
           │    filterExpression: company == "HDFC Bank"                   │
           │    1. Embed user question → 1536-dim vector                   │
           │    2. PGVector ANN search (HNSW) + metadata filter            │
           │    3. Retrieve top-5 relevant chunks                           │
           │    4. Inject as SYSTEM context into prompt                     │
           │    5. LLM generates grounded answer                            │
           │                                                                │
           └────────────────────────────────────────────────────────────────┘

                    ┌─ Modular RAG ────────────────────────────────────────┐
                    │                                                       │
  GET /api/rag/query/advanced?question=...&company=...&docType=...          │
           │                                                                │
           ▼                                                                │
  RagQueryService.queryDocumentModular(question, company, docType)          │
           │                                                                │
           │  RetrievalAugmentationAdvisor                                 │
           │                                                                │
           │  PRE-RETRIEVAL (Query Transformation)                          │
           │    RewriteQueryTransformer                                     │
           │    ├─ Original: "What was HDFC's NPA in FY24?"                │
           │    └─ Rewritten: "HDFC Bank gross non-performing assets        │
           │                    percentage fiscal year 2024 annual report"  │
           │    (Improves semantic match in vector space)                   │
           │                    │                                           │
           │  RETRIEVAL                                                     │
           │    VectorStoreDocumentRetriever                               │
           │    ├─ similarityThreshold: 0.50 (wider net)                   │
           │    ├─ topK: 8 (more context)                                   │
           │    └─ filterExpression: company AND docType                    │
           │                    │                                           │
           │  POST-RETRIEVAL (Augmentation)                                 │
           │    Chunks injected with citation metadata                      │
           │                    │                                           │
           │  GENERATION                                                    │
           │    LLM generates answer strictly from retrieved context        │
           │                                                                │
           └────────────────────────────────────────────────────────────────┘
```

---

## 6. Advisor Chain Internals

The `ChatClient` in `ChatClientConfig.java` wires all 5 advisors. Spring AI calls them in order of `getOrder()`:

```
Request flows DOWN (pre-processing) then UP (post-processing)

 User Request
      │
      ▼
┌─────────────────────────────────────┐  order = -100
│  PromptInjectionDefenseAdvisor      │  (FIRST)
│                                     │
│  PRE:  Scan userText with 8 regex   │
│        patterns for injection       │
│        Replace matches → "[removed]"│
│                                     │
│  POST: Pass-through (no change)     │
└────────────────┬────────────────────┘
                 │ sanitized request
                 ▼
┌─────────────────────────────────────┐  order = 0
│  MessageChatMemoryAdvisor           │  (Spring AI built-in)
│                                     │
│  PRE:  Load conversation history    │
│        for sessionId from ChatMemory│
│        Prepend as Message[] to ctx  │
│                                     │
│  POST: Save new user+assistant msgs │
│        to ChatMemory                │
└────────────────┬────────────────────┘
                 │
                 ▼
┌─────────────────────────────────────┐  order = 0
│  QuestionAnswerAdvisor              │  (Spring AI built-in)
│                                     │
│  PRE:  Embed question               │
│        Search VectorStore           │
│        Inject top-K docs as context │
│                                     │
│  POST: Pass-through                 │
└────────────────┬────────────────────┘
                 │
                 ▼
                LLM Call + Tool Calling Loop
                 │
                 ▼
┌─────────────────────────────────────┐  order = 100
│  ComplianceGuardrailAdvisor         │  (NEAR LAST)
│                                     │
│  PRE:  Check userText for 7         │
│        prohibited phrases           │
│        Short-circuit if found       │
│                                     │
│  POST: Append SEBI disclaimer to    │
│        every assistant response     │
└────────────────┬────────────────────┘
                 │
                 ▼
┌─────────────────────────────────────┐  order = MAX_INT
│  SimpleLoggerAdvisor                │  (LAST)
│                                     │
│  PRE:  Log request summary          │
│  POST: Log response summary         │
└────────────────┬────────────────────┘
                 │
                 ▼
       Final Response to Controller
```

---

## 7. MCP Server Integration

The `fingenius-mcp-server` implements the [Model Context Protocol](https://modelcontextprotocol.io) using `spring-ai-mcp-server-webmvc-spring-boot-starter`. It enables external AI agents and Claude Desktop to call FinGenius financial tools.

```
  ┌──────────────────────┐        MCP Protocol (HTTP/SSE)
  │   MCP Clients        │ ──────────────────────────────────►  fingenius-mcp-server :8082
  │                      │
  │  Claude Desktop      │   POST /mcp/message                 McpSecurityConfig
  │  AI Agents           │   GET  /mcp/sse                     └─ OAuth2 JWT validation
  │  LangChain           │   GET  /actuator/health              └─ @PreAuthorize checks
  └──────────────────────┘
                                                                FinancialMcpTools
                                                                ├─ getQuote(ticker)
                                                                ├─ getHistoricalPrices(ticker, period)
                                                                ├─ getSectorPerformance(sector)
                                                                ├─ placeOrder(...)  ← TRADER role only
                                                                └─ getFinancialRatios(ticker)

                                                                FinancialMcpResources
                                                                ├─ fin://schema/nse-listed
                                                                ├─ fin://regulations/sebi-categories
                                                                └─ fin://reference/abbreviations

MCP Tool Discovery Flow:
  Client connects → Server sends tools/list
  Client sends tools/call { name, arguments }
  Server invokes @Tool method
  Server returns result as JSON
  OAuth2 JWT required for all /mcp/** paths
  TRADER role required for placeOrder
```

**MCP Server Configuration** (`application.yml`):
```yaml
spring:
  ai:
    mcp:
      server:
        name: fingenius-financial-mcp
        version: 1.0.0
        description: "FinGenius AI - Financial Intelligence MCP Server"
        sse-message-endpoint: /mcp/message
```

---

## 8. Infrastructure Topology

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                          Docker Compose Network: fingenius-net               │
│                                                                              │
│  ┌──────────────────────┐    ┌──────────────────────┐                       │
│  │  fingenius-postgres  │    │   fingenius-ollama   │                       │
│  │  pgvector/pgvector   │    │   ollama/ollama:latest│                       │
│  │  :5432               │    │   :11434              │                       │
│  │                      │    │                      │                       │
│  │  Databases:          │    │  Models (pulled):    │                       │
│  │  - fingenius         │    │  - llama3.2 (chat)   │                       │
│  │  - fingenius_dev     │    │  - nomic-embed-text  │                       │
│  │                      │    │    (embeddings)      │                       │
│  │  Extensions:         │    │                      │                       │
│  │  - vector (PGVector) │    │  GPU: optional       │                       │
│  │                      │    │  (NVIDIA via deploy  │                       │
│  │  Volumes: pgdata      │    │   resources config)  │                       │
│  └──────────────────────┘    └──────────────────────┘                       │
│                                                                              │
│  ┌──────────────────────┐    ┌──────────────────────┐                       │
│  │   fingenius-redis    │    │  fingenius-kafka      │                       │
│  │   redis:7-alpine     │    │  cp-kafka:7.7.0       │                       │
│  │   :6379              │    │  :9092                │                       │
│  │                      │    │                      │                       │
│  │  Usage:              │    │  + fingenius-         │                       │
│  │  - Rate limiting     │    │    zookeeper :2181   │                       │
│  │  - Session cache     │    │                      │                       │
│  │  - Response cache    │    │  Auto-create topics  │                       │
│  └──────────────────────┘    └──────────────────────┘                       │
│                                                                              │
│  ┌──────────────────────┐    ┌──────────────────────┐                       │
│  │  fingenius-prometheus│    │  fingenius-grafana   │                       │
│  │  prom/prometheus     │    │  grafana/grafana     │                       │
│  │  :9090               │    │  :3001 (host)        │                       │
│  │                      │    │  :3000 (container)   │                       │
│  │  Scrapes every 15s:  │    │                      │                       │
│  │  - :8080/actuator/   │    │  Login: admin /      │                       │
│  │    prometheus        │    │         fingenius    │                       │
│  │  - :8081/actuator/   │    │                      │                       │
│  │    prometheus        │    │  Auto-provisioned:   │                       │
│  │  - :8082/actuator/   │    │  - Prometheus DS     │                       │
│  │    prometheus        │    │  - Spring AI dash    │                       │
│  └──────────────────────┘    └──────────────────────┘                       │
│                                                                              │
└──────────────────────────────────────────────────────────────────────────────┘

Host Machine ports exposed:
  5432  PostgreSQL/PGVector
  6379  Redis
  9092  Kafka
  11434 Ollama
  9090  Prometheus
  3001  Grafana
```

---

## 9. Database Schema

```sql
-- PGVector extension (auto-enabled by init-db.sql)
CREATE EXTENSION IF NOT EXISTS vector;

-- Spring AI vector store (auto-created by Spring AI on startup)
-- initialize-schema: true in application.yml
CREATE TABLE vector_store (
    id        UUID    DEFAULT gen_random_uuid() PRIMARY KEY,
    content   TEXT,                          -- chunk text
    metadata  JSON,                          -- company, docType, fiscalYear, source, ingestedAt
    embedding vector(1536)                   -- OpenAI / nomic-embed-text dimensions
);
CREATE INDEX idx_vector_store_hnsw
    ON vector_store USING hnsw (embedding vector_cosine_ops);

-- JDBC Chat Memory (prod profile)
CREATE TABLE spring_ai_chat_memory (
    conversation_id VARCHAR(255) NOT NULL,
    content         TEXT         NOT NULL,
    type            VARCHAR(50)  NOT NULL,   -- USER, ASSISTANT, SYSTEM
    timestamp       TIMESTAMP    DEFAULT now()
);
CREATE INDEX idx_chat_memory_conversation ON spring_ai_chat_memory (conversation_id);

-- Document ingestion tracking
CREATE TABLE document_metadata (
    id          SERIAL PRIMARY KEY,
    company     VARCHAR(200) NOT NULL,
    doc_type    VARCHAR(100) NOT NULL,       -- annual_report, rbi_circular, sebi_filing
    fiscal_year VARCHAR(20),                 -- FY24, FY25
    filename    VARCHAR(500),
    chunk_count INT,
    ingested_at TIMESTAMP DEFAULT now()
);
```

**Metadata filter keys** (used in RAG vector search):
```
company     — "HDFC Bank", "TCS", "Reliance Industries"
docType     — "annual_report" | "rbi_circular" | "sebi_filing" | "earnings_call"
fiscalYear  — "FY24" | "FY25"
source      — original filename
ingestedAt  — ISO-8601 timestamp
```

---

## 10. Observability Stack

```
Spring Boot Services                   Prometheus              Grafana
┌─────────────────────────────┐        ┌───────────┐          ┌──────────────┐
│ /actuator/prometheus        │ ◄──15s─┤ Scrape    │ ◄──query─┤ Dashboard    │
│                             │        │ Config    │          │              │
│ Metrics exposed:            │        └───────────┘          │ Panels:      │
│                             │                               │ - LLM latency│
│  gen_ai_client_*            │                               │ - Token usage│
│  ├─ gen_ai_client_operation_│                               │ - Error rates│
│  │   duration (histogram)   │                               │ - RAG recall │
│  ├─ gen_ai_client_token_    │                               │ - Tool calls │
│  │   usage (counter)        │                               └──────────────┘
│  └─ gen_ai_client_error_    │
│      count (counter)        │
│                             │
│  spring_ai_advisor_*        │
│  spring_ai_rag_*            │
│  http_server_requests_*     │
│  jvm_memory_used_bytes      │
└─────────────────────────────┘

Configuration (application.yml):
  spring.ai.chat.observations.log-prompt: true
  management.endpoints.web.exposure.include: health,info,metrics,prometheus
  management.metrics.tags.app: fingenius-ai
```

---

## 11. Security Architecture

```
┌──────────────────────────────────────────────────────────────────────┐
│                     Security Layers                                  │
│                                                                      │
│  1. Application-level (Chat Service)                                 │
│     - PromptInjectionDefenseAdvisor: regex-based input sanitization  │
│     - ComplianceGuardrailAdvisor: phrase blocking + disclaimers      │
│     - CORS: allowed-origins = localhost:5173, localhost:3000          │
│                                                                      │
│  2. MCP Server — OAuth2 Resource Server                              │
│     - All /mcp/** endpoints require valid JWT                        │
│     - JWT verified against JWKS endpoint                             │
│     - Stateless sessions (SessionCreationPolicy.STATELESS)           │
│     - Method security (@PreAuthorize):                               │
│       placeOrder → @PreAuthorize("hasRole('TRADER')")                │
│                                                                      │
│  3. Infrastructure                                                   │
│     - Docker network isolation (fingenius-net bridge)                │
│     - Services communicate by container name, not host               │
│     - Credentials via environment variables (never hardcoded)        │
│       DB_USERNAME, DB_PASSWORD, OPENAI_API_KEY, ANTHROPIC_API_KEY   │
│                                                                      │
│  4. Observability / Audit                                            │
│     - SimpleLoggerAdvisor logs all AI interactions                   │
│     - Actuator health + info publicly accessible                     │
│     - Metrics endpoint requires authentication in prod               │
└──────────────────────────────────────────────────────────────────────┘
```

---

## 12. Spring Profile Strategy

| Profile | Active Models | Memory | Log Level | Use Case |
|---|---|---|---|---|
| `dev,openai` | OpenAI GPT-4o | InMemory | DEBUG | Local development with cloud AI |
| `dev,anthropic` | Anthropic Claude Sonnet | InMemory | DEBUG | Claude/thinking mode testing |
| `dev,ollama` | Ollama llama3.2 | InMemory | DEBUG | Fully local / offline development |
| `prod,openai` | OpenAI GPT-4o | JDBC | INFO/WARN | Production with OpenAI |
| `prod,anthropic` | Anthropic Claude | JDBC | INFO/WARN | Production with Anthropic |

**Switching profiles:**
```bash
# Use OpenAI (default)
SPRING_PROFILES_ACTIVE=dev,openai mvn spring-boot:run -pl fingenius-chat-service

# Use Anthropic Claude
SPRING_PROFILES_ACTIVE=dev,anthropic mvn spring-boot:run -pl fingenius-chat-service

# Use Ollama (local, no API key)
SPRING_PROFILES_ACTIVE=dev,ollama mvn spring-boot:run -pl fingenius-chat-service
```

---

*Architecture documented by Ashish | the100xHuman — FinGenius AI v1.0.0-SNAPSHOT*
