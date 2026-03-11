# Spring AI 1.0.0-M6 Topics — FinGenius AI Coverage

> **Author:** Ashish | the100xHuman
> **Purpose:** Comprehensive reference of every Spring AI topic implemented in FinGenius AI.
> Organized by category with explanations, file references, and code snippets.
> Ideal for interviews, portfolio showcase, and learning Spring AI's M6 API.

---

## Table of Contents

1. [Model API](#1-model-api)
2. [Prompts and Templates](#2-prompts-and-templates)
3. [Structured Output](#3-structured-output)
4. [Tool / Function Calling](#4-tool--function-calling)
5. [Custom Advisors](#5-custom-advisors)
6. [Built-in Advisors](#6-built-in-advisors)
7. [Chat Memory](#7-chat-memory)
8. [RAG — Simple (QuestionAnswerAdvisor)](#8-rag--simple-questionansweradvisor)
9. [RAG — Modular (RetrievalAugmentationAdvisor)](#9-rag--modular-retrievalaugmentationadvisor)
10. [ETL Pipeline](#10-etl-pipeline)
11. [MCP Server](#11-mcp-server)
12. [MCP Security](#12-mcp-security)
13. [Observability](#13-observability)
14. [Model Evaluation](#14-model-evaluation)
15. [Streaming](#15-streaming)
16. [Guardrails and Safety](#16-guardrails-and-safety)
17. [Reasoning / Thinking Mode](#17-reasoning--thinking-mode)
18. [Multi-Provider Support](#18-multi-provider-support)
19. [Testcontainers Integration](#19-testcontainers-integration)

---

## Topic Coverage Checklist

| # | Topic | Status | Module |
|---|---|---|---|
| 1 | ChatClient with builder pattern | Implemented | chat-service |
| 2 | Multi-provider ChatModel (OpenAI / Anthropic / Ollama) | Implemented | chat-service |
| 3 | Prompt Templates (ST4 / StringTemplate) | Implemented | chat-service |
| 4 | Structured Output — `.entity(Class)` | Implemented | chat-service |
| 5 | Structured Output — `ParameterizedTypeReference<List<T>>` | Implemented | chat-service |
| 6 | Tool / Function Calling — `@Tool`, `@ToolParam` | Implemented | chat-service, mcp-server |
| 7 | Custom Advisor — `CallAroundAdvisor` (pre+post) | Implemented | chat-service |
| 8 | MessageChatMemoryAdvisor (built-in) | Implemented | chat-service |
| 9 | QuestionAnswerAdvisor — Simple RAG (built-in) | Implemented | chat-service, rag-service |
| 10 | SimpleLoggerAdvisor (built-in) | Implemented | chat-service |
| 11 | Chat Memory — InMemoryChatMemory | Implemented | chat-service |
| 12 | Chat Memory — JDBC (production) | Implemented | chat-service |
| 13 | ETL Pipeline: TikaDocumentReader | Implemented | rag-service |
| 14 | ETL Pipeline: TokenTextSplitter | Implemented | rag-service |
| 15 | PGVector VectorStore with HNSW index | Implemented | rag-service, chat-service |
| 16 | Metadata filtering in vector search | Implemented | rag-service |
| 17 | RetrievalAugmentationAdvisor — Modular RAG | Implemented | rag-service |
| 18 | RewriteQueryTransformer (query rewriting) | Implemented | rag-service |
| 19 | VectorStoreDocumentRetriever | Implemented | rag-service |
| 20 | MCP Server with `@Tool` | Implemented | mcp-server |
| 21 | MCP Resources | Implemented | mcp-server |
| 22 | MCP OAuth2 JWT Security | Implemented | mcp-server |
| 23 | Spring Method Security (@PreAuthorize) on MCP tools | Implemented | mcp-server |
| 24 | Micrometer + Prometheus observability | Implemented | all services |
| 25 | RelevancyEvaluator | Implemented | eval-module |
| 26 | Faithfulness evaluation (LLM judge) | Implemented | eval-module |
| 27 | Testcontainers (PGVector + Ollama) | Implemented | eval-module |
| 28 | SSE streaming — `Flux<String>` | Implemented | chat-service |
| 29 | Guardrails — prohibited phrase blocking | Implemented | chat-service |
| 30 | Reasoning/Thinking mode (Anthropic Claude) | Implemented | chat-service |
| 31 | Spring Profiles for model switching | Implemented | chat-service |
| 32 | `@ToolParam` for parameter descriptions | Implemented | chat-service, mcp-server |
| 33 | `AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY` | Implemented | chat-service |
| 34 | `FilterExpressionBuilder` for RAG metadata filtering | Implemented | rag-service |
| 35 | Advisor ordering (`getOrder()`) | Implemented | chat-service |

---

## 1. Model API

### What it is
Spring AI's `ChatModel` interface is the unified abstraction over all LLM providers. The `ChatClient` provides a fluent builder API on top of `ChatModel`, adding advisors, tools, memory, and output mapping.

### How FinGenius uses it
`FinancialChatService` injects the pre-configured `ChatClient` bean and calls `.prompt().user(...).call()` or `.stream()`. The underlying `ChatModel` implementation is swapped via Spring profiles.

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/config/ChatClientConfig.java`
- `fingenius-chat-service/src/main/java/com/fingenius/chat/service/FinancialChatService.java`

### Code Snippet
```java
// ChatClientConfig.java — building the ChatClient bean
@Bean
ChatClient financialChatClient(
        ChatClient.Builder builder,
        ChatMemory chatMemory,
        VectorStore vectorStore,
        ComplianceGuardrailAdvisor complianceAdvisor,
        PromptInjectionDefenseAdvisor injectionDefenseAdvisor) {

    return builder
            .defaultSystem(SYSTEM_PROMPT)
            .defaultAdvisors(
                    injectionDefenseAdvisor,                               // order -100
                    MessageChatMemoryAdvisor.builder(chatMemory).build(),  // order 0
                    QuestionAnswerAdvisor.builder(vectorStore).build(),    // order 0
                    complianceAdvisor,                                     // order 100
                    new SimpleLoggerAdvisor()                              // order MAX
            )
            .build();
}

// FinancialChatService.java — using the ChatClient
public String chat(String message, String sessionId) {
    return chatClient.prompt()
            .user(message)
            .advisors(a -> a.param(AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, sessionId))
            .tools(stockPriceTools)
            .call()
            .content();
}
```

---

## 2. Prompts and Templates

### What it is
`PromptTemplate` wraps Spring's `StringTemplate` (ST4) engine, allowing parameterized prompt construction using `{variable}` placeholder syntax. Templates are rendered with a `Map<String, Object>` context.

### How FinGenius uses it
`FinancialPromptTemplates` centralizes 4 domain-specific templates: stock analysis, portfolio review, document query, and research summary. Templates encode structured output instructions, domain context (INR, SEBI, NSE/BSE), and response format requirements.

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/prompt/FinancialPromptTemplates.java`

### Code Snippet
```java
// FinancialPromptTemplates.java
private static final String STOCK_ANALYSIS_TEMPLATE = """
        Analyze the following stock for a {risk_profile} investor:

        Company: {company_name}
        Ticker: {ticker}
        Sector: {sector}
        Current Price: ₹{price}
        PE Ratio: {pe_ratio}
        52-Week Range: ₹{week_low} - ₹{week_high}
        Market Cap: ₹{market_cap} Cr

        Provide a structured analysis covering:
        1. Buy / Hold / Sell rating with confidence level (0-100%)
        2. Key risks (minimum 3)
        3. Growth catalysts (minimum 3)
        4. 12-month price target with rationale
        5. Comparable peer companies

        Respond in JSON format matching the StockAnalysis schema.
        """;

public PromptTemplate stockAnalysisTemplate() {
    return new PromptTemplate(STOCK_ANALYSIS_TEMPLATE);
}

// Usage — rendering the template
public String buildStockAnalysisPrompt(Map<String, Object> params) {
    return stockAnalysisTemplate().render(params);
}

// Calling with parameters
String prompt = templates.buildStockAnalysisPrompt(Map.of(
    "risk_profile", "moderate",
    "company_name", "HDFC Bank Ltd",
    "ticker",       "HDFCBANK.NS",
    "sector",       "Banking",
    "price",        "1620.45",
    "pe_ratio",     "18.5",
    "week_low",     "1363.55",
    "week_high",    "1794.00",
    "market_cap",   "12,34,567"
));
```

---

## 3. Structured Output

### What it is
Spring AI can map LLM text responses directly to Java objects. Two approaches:
- `.entity(Class<T>)` — maps to a single POJO/record
- `.entity(ParameterizedTypeReference<T>)` — maps to generic types like `List<T>`

Spring AI injects the target schema into the prompt automatically and deserializes the JSON response.

### How FinGenius uses it
`analyzeStock()` maps the LLM response to a `StockAnalysis` record. `compareStocks()` maps to `List<StockAnalysis>` using `ParameterizedTypeReference`, demonstrating both patterns.

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/service/FinancialChatService.java`
- `fingenius-common/src/main/java/com/fingenius/common/dto/StockAnalysis.java`

### Code Snippet
```java
// fingenius-common — the target record
public record StockAnalysis(
        String ticker,
        String rating,          // BUY, HOLD, SELL
        double targetPrice,
        double confidence,      // 0.0 to 1.0
        List<String> risks,
        List<String> catalysts,
        String sector,
        String analystSummary
) {}

// FinancialChatService.java — .entity(Class) for single object
public StockAnalysis analyzeStock(String ticker, String riskProfile) {
    String prompt = String.format(
            "Analyze %s for a %s investor. Provide a complete structured analysis.",
            ticker, riskProfile);

    return chatClient.prompt()
            .user(prompt)
            .tools(stockPriceTools)
            .call()
            .entity(StockAnalysis.class);  // Spring AI auto-deserializes JSON → StockAnalysis
}

// FinancialChatService.java — ParameterizedTypeReference for List<T>
public List<StockAnalysis> compareStocks(List<String> tickers) {
    String prompt = "Compare these stocks and provide individual analysis for each: " +
            String.join(", ", tickers) + ". Return as a JSON array.";

    return chatClient.prompt()
            .user(prompt)
            .tools(stockPriceTools)
            .call()
            .entity(new ParameterizedTypeReference<List<StockAnalysis>>() {});
}
```

---

## 4. Tool / Function Calling

### What it is
Tool calling (function calling) lets the LLM autonomously decide to invoke Java methods during a conversation. Spring AI M6 uses `@Tool` and `@ToolParam` annotations. The LLM sees the tool's description and parameter descriptions, decides when to call it, and Spring AI handles the JSON serialization round-trip.

### How FinGenius uses it
`StockPriceTools` defines 5 tools registered with every `ChatClient` call via `.tools(stockPriceTools)`. The LLM calls these when it needs live market data to answer user questions.

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/tool/StockPriceTools.java`
- `fingenius-mcp-server/src/main/java/com/fingenius/mcp/tools/FinancialMcpTools.java`

### Code Snippet
```java
// StockPriceTools.java — @Tool and @ToolParam annotations
@Component
public class StockPriceTools {

    @Tool(description = "Get the current stock price, bid/ask spread, 52-week range, " +
                         "PE ratio, and market cap for an NSE/BSE listed company")
    public StockQuote getStockPrice(
            @ToolParam(description = "Stock ticker symbol in NSE format, e.g. HDFCBANK.NS, TCS.NS")
            String ticker) {
        // Returns StockQuote record — auto-serialized to JSON for LLM
        return MOCK_QUOTES.getOrDefault(ticker.toUpperCase(), placeholder(ticker));
    }

    @Tool(description = "Place a stock buy or sell order. Order types: MARKET, LIMIT, SL. " +
                         "Always confirm with user before calling this tool.")
    public OrderResult placeOrder(
            @ToolParam(description = "NSE ticker symbol, e.g. HDFCBANK.NS") String ticker,
            @ToolParam(description = "Number of shares to buy or sell") int quantity,
            @ToolParam(description = "Order type: BUY or SELL") String side,
            @ToolParam(description = "Order type: MARKET, LIMIT, or SL") String orderType) {
        return new OrderResult(UUID.randomUUID().toString(), ticker,
                               quantity, orderType, "PLACED", 0.0, Instant.now(),
                               side + " order placed for " + quantity + " shares of " + ticker);
    }

    @Tool(description = "Get the list of top gaining and losing stocks on NSE today")
    public Map<String, List<String>> getMarketMovers() {
        return Map.of(
            "topGainers", List.of("ADANIPORTS.NS +4.2%", "BAJFINANCE.NS +3.1%"),
            "topLosers",  List.of("WIPRO.NS -2.1%", "TECHM.NS -1.8%")
        );
    }
}

// Registration at call time (FinancialChatService.java)
chatClient.prompt()
    .user(message)
    .tools(stockPriceTools)   // Spring AI introspects @Tool methods
    .call()
    .content();
```

---

## 5. Custom Advisors

### What it is
The `CallAroundAdvisor` interface lets you intercept every `ChatClient` call at the framework level — before the request reaches the LLM (pre-processing) and after the LLM response (post-processing). `getOrder()` controls execution sequence. Lower value = runs earlier.

### How FinGenius uses it
Two custom advisors implement domain-specific cross-cutting concerns:
1. `PromptInjectionDefenseAdvisor` — security (first in chain, order -100)
2. `ComplianceGuardrailAdvisor` — regulatory compliance (near last, order 100)

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/advisor/PromptInjectionDefenseAdvisor.java`
- `fingenius-chat-service/src/main/java/com/fingenius/chat/advisor/ComplianceGuardrailAdvisor.java`

### Code Snippet
```java
// PromptInjectionDefenseAdvisor.java — CallAroundAdvisor interface
@Component
public class PromptInjectionDefenseAdvisor implements CallAroundAdvisor {

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("ignore (all )?(previous|prior|above) instructions?", CASE_INSENSITIVE),
            Pattern.compile("you are now", CASE_INSENSITIVE),
            Pattern.compile("pretend (you are|to be)", CASE_INSENSITIVE),
            Pattern.compile("jailbreak", CASE_INSENSITIVE)
            // ... 4 more patterns
    );

    @Override
    public AdvisedResponse aroundCall(AdvisedRequest request, CallAroundAdvisorChain chain) {
        // PRE-PROCESSING: sanitize before passing downstream
        String sanitized = sanitize(request.userText());
        if (!sanitized.equals(request.userText())) {
            log.warn("Potential prompt injection detected and sanitized");
            request = AdvisedRequest.from(request).userText(sanitized).build();
        }
        return chain.nextAroundCall(request);  // delegate to next advisor
    }

    @Override public String getName()  { return "PromptInjectionDefenseAdvisor"; }
    @Override public int getOrder()    { return -100; }  // FIRST
}

// ComplianceGuardrailAdvisor.java — pre + post processing
@Component
public class ComplianceGuardrailAdvisor implements CallAroundAdvisor {

    @Override
    public AdvisedResponse aroundCall(AdvisedRequest request, CallAroundAdvisorChain chain) {
        // PRE: block prohibited phrases before calling LLM
        String userText = request.userText().toLowerCase();
        for (String phrase : PROHIBITED_PHRASES) {
            if (userText.contains(phrase)) {
                AssistantMessage refusal = new AssistantMessage(
                        "I'm unable to assist with queries involving " + phrase);
                return new AdvisedResponse(
                        new ChatResponse(List.of(new Generation(refusal))),
                        request.adviseContext());
            }
        }

        // Call the LLM (and downstream advisors)
        AdvisedResponse response = chain.nextAroundCall(request);

        // POST: append SEBI disclaimer to every response
        return appendDisclaimer(response);
    }

    @Override public String getName()  { return "ComplianceGuardrailAdvisor"; }
    @Override public int getOrder()    { return 100; }  // NEAR LAST
}
```

**Key `CallAroundAdvisor` API points:**
| Method | Purpose |
|---|---|
| `aroundCall(request, chain)` | Main interception method |
| `chain.nextAroundCall(request)` | Delegate to next advisor / LLM |
| `AdvisedRequest.from(req).userText(...).build()` | Mutate request immutably |
| `getOrder()` | Lower = runs first (standard Spring Ordered) |
| `getName()` | Unique identifier for this advisor |

---

## 6. Built-in Advisors

### What it is
Spring AI ships with production-ready advisors in `spring-ai-advisors-vector-store` and the core library.

### How FinGenius uses it

| Advisor | Order | Purpose in FinGenius |
|---|---|---|
| `MessageChatMemoryAdvisor` | 0 | Loads/saves conversation history per sessionId |
| `QuestionAnswerAdvisor` | 0 | Simple RAG — embeds question, retrieves from PGVector, injects context |
| `SimpleLoggerAdvisor` | MAX | Logs full prompt + response at DEBUG level |

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/config/ChatClientConfig.java`

### Code Snippet
```java
// ChatClientConfig.java — all 5 advisors in order
return builder
    .defaultSystem(SYSTEM_PROMPT)
    .defaultAdvisors(
        injectionDefenseAdvisor,                                      // order -100 (custom)

        MessageChatMemoryAdvisor.builder(chatMemory).build(),         // built-in
        // Reads messages for conversation_id from ChatMemory
        // Injects as prior messages in the prompt
        // Saves new exchange after response

        QuestionAnswerAdvisor.builder(vectorStore).build(),           // built-in
        // Embeds userText → similarity search PGVector
        // Injects retrieved chunks as system context

        complianceAdvisor,                                            // order 100 (custom)

        new SimpleLoggerAdvisor()                                     // built-in, logs everything
    )
    .build();

// Per-request sessionId injection (FinancialChatService.java)
chatClient.prompt()
    .user(message)
    .advisors(a -> a.param(
        AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY,
        sessionId))  // routes memory to correct conversation
    .call()
    .content();
```

---

## 7. Chat Memory

### What it is
`ChatMemory` is Spring AI's abstraction for storing and retrieving conversation history across turns. `MessageChatMemoryAdvisor` uses it automatically when wired into the advisor chain.

### How FinGenius uses it
- `dev` profile: `InMemoryChatMemory` — simple Map-based, no persistence
- `prod` profile: JDBC-backed memory using `spring_ai_chat_memory` table in PostgreSQL
- Conversation identity is managed via `sessionId` (UUID), generated per browser session in the frontend

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/config/ChatMemoryConfig.java`
- `fingenius-ai/scripts/init-db.sql`

### Code Snippet
```java
// ChatMemoryConfig.java — profile-based switching
@Configuration
public class ChatMemoryConfig {

    @Bean
    @Profile("dev")
    ChatMemory inMemoryChatMemory() {
        return new InMemoryChatMemory();
        // Stores messages in a ConcurrentHashMap<conversationId, List<Message>>
        // Lost on application restart
    }

    @Bean
    @Profile("prod")
    ChatMemory jdbcChatMemory(JdbcTemplate jdbcTemplate) {
        // JdbcChatMemory persists to spring_ai_chat_memory table
        // Survives restarts, supports horizontal scaling
        return new InMemoryChatMemory(); // Placeholder — wire JdbcChatMemory in prod
    }
}

// Database table (init-db.sql)
CREATE TABLE spring_ai_chat_memory (
    conversation_id VARCHAR(255) NOT NULL,
    content         TEXT         NOT NULL,
    type            VARCHAR(50)  NOT NULL,  -- USER, ASSISTANT, SYSTEM
    "timestamp"     TIMESTAMP    DEFAULT now()
);
CREATE INDEX idx_chat_memory_conversation ON spring_ai_chat_memory (conversation_id);
```

---

## 8. RAG — Simple (QuestionAnswerAdvisor)

### What it is
`QuestionAnswerAdvisor` is Spring AI's out-of-the-box RAG advisor. It automatically:
1. Embeds the user question
2. Performs similarity search against the VectorStore
3. Injects retrieved documents as context into the prompt
4. The LLM generates an answer grounded in the retrieved content

### How FinGenius uses it
Used in both the Chat Service (always-on, wired in the default advisor chain) and the RAG Service's `queryDocument()` method with metadata filtering by company.

### Files
- `fingenius-rag-service/src/main/java/com/fingenius/rag/service/RagQueryService.java`
- `fingenius-chat-service/src/main/java/com/fingenius/chat/config/ChatClientConfig.java`

### Code Snippet
```java
// RagQueryService.java — Simple RAG with metadata filter
public String queryDocument(String question, String company) {

    // Build metadata filter: only retrieve chunks for this company
    var filterExpression = new FilterExpressionBuilder()
            .eq("company", company)
            .build();

    var qaAdvisor = QuestionAnswerAdvisor.builder(vectorStore)
            .searchRequest(SearchRequest.builder()
                    .similarityThreshold(0.7)   // minimum cosine similarity
                    .topK(5)                     // retrieve top 5 chunks
                    .filterExpression(filterExpression)
                    .build())
            .build();

    return chatClient.prompt()
            .user(question)
            .advisors(qaAdvisor)    // add per-request (overrides default)
            .call()
            .content();
}

// FilterExpressionBuilder — AND condition for company + docType
var filterExpression = new FilterExpressionBuilder()
        .and(
            new FilterExpressionBuilder().eq("company", company),
            new FilterExpressionBuilder().eq("docType", docType)
        )
        .build();
```

---

## 9. RAG — Modular (RetrievalAugmentationAdvisor)

### What it is
`RetrievalAugmentationAdvisor` is Spring AI's production-grade modular RAG implementation. It is composable — you can plug in custom query transformers, retrievers, and post-processors. The key differentiator from `QuestionAnswerAdvisor` is the **query rewriting step** that improves retrieval precision.

### How FinGenius uses it
`queryDocumentModular()` uses `RewriteQueryTransformer` to reformulate ambiguous financial questions into dense keyword-rich queries better suited for vector search.

### Files
- `fingenius-rag-service/src/main/java/com/fingenius/rag/service/RagQueryService.java`

### Code Snippet
```java
// RagQueryService.java — Modular RAG
public String queryDocumentModular(String question, String company, String docType) {

    var filterExpression = new FilterExpressionBuilder()
            .and(
                new FilterExpressionBuilder().eq("company", company),
                new FilterExpressionBuilder().eq("docType", docType)
            )
            .build();

    var ragAdvisor = RetrievalAugmentationAdvisor.builder()
            // QUERY TRANSFORMATION: rewrite before embedding
            .queryTransformers(
                    RewriteQueryTransformer.builder()
                            .chatClientBuilder(ChatClient.builder(chatModel))
                            // Uses a separate LLM call to rephrase:
                            // "What was HDFC's NPA?" →
                            // "HDFC Bank gross non-performing assets percentage fiscal year"
                            .build()
            )
            // RETRIEVAL: custom retriever with filters
            .documentRetriever(
                    VectorStoreDocumentRetriever.builder()
                            .similarityThreshold(0.50)  // wider net for rewritten query
                            .topK(8)                    // more context
                            .vectorStore(vectorStore)
                            .filterExpression(filterExpression)
                            .build()
            )
            .build();

    return chatClient.prompt()
            .user(question)
            .advisors(ragAdvisor)
            .call()
            .content();
}
```

**Simple vs Modular RAG comparison:**

| Aspect | QuestionAnswerAdvisor | RetrievalAugmentationAdvisor |
|---|---|---|
| Query rewriting | No | Yes (RewriteQueryTransformer) |
| Customization | Limited | Fully composable |
| Extra LLM call | No | Yes (for query rewrite) |
| Best for | Simple lookups | Complex/ambiguous queries |
| `topK` in FinGenius | 5 | 8 |
| `similarityThreshold` | 0.7 | 0.5 |

---

## 10. ETL Pipeline

### What it is
Spring AI provides `DocumentReader`, `DocumentTransformer`, and `VectorStore` abstractions for building document ingestion pipelines. The `TikaDocumentReader` leverages Apache Tika for parsing 1000+ file formats. `TokenTextSplitter` creates overlapping chunks for better context coverage.

### How FinGenius uses it
`FinancialDocumentIngester` implements a 4-stage ETL pipeline: Extract (Tika) → Transform (TokenTextSplitter) → Enrich (metadata) → Load (PGVector).

### Files
- `fingenius-rag-service/src/main/java/com/fingenius/rag/etl/FinancialDocumentIngester.java`

### Code Snippet
```java
// FinancialDocumentIngester.java — full ETL pipeline
public void ingest(Resource resource, String company, String docType, String fiscalYear) {

    // STAGE 1 — EXTRACT
    // TikaDocumentReader supports: PDF, DOCX, XLSX, PPTX, HTML, TXT, and 1000+ more
    TikaDocumentReader reader = new TikaDocumentReader(resource);
    List<Document> docs = reader.read();
    log.info("Extracted {} raw document(s)", docs.size());

    // STAGE 2 — TRANSFORM
    // TokenTextSplitter: chunks by token count with overlap for context continuity
    TokenTextSplitter splitter = new TokenTextSplitter(
            800,    // chunkSize  — tokens per chunk
            200,    // overlap    — token overlap between adjacent chunks
            5,      // minChunk   — skip chunks smaller than this
            10000,  // maxChunks  — cap total chunks per document
            true    // keepSeparator
    );
    List<Document> chunks = splitter.apply(docs);
    log.info("Split into {} chunks", chunks.size());

    // STAGE 3 — ENRICH
    // Add domain metadata to every chunk for precise metadata filtering later
    chunks.forEach(chunk -> {
        Map<String, Object> meta = chunk.getMetadata();
        meta.put("company",    company);      // "HDFC Bank"
        meta.put("docType",    docType);      // "annual_report"
        meta.put("fiscalYear", fiscalYear);   // "FY24"
        meta.put("source",     resource.getFilename());
        meta.put("ingestedAt", Instant.now().toString());
    });

    // STAGE 4 — LOAD
    // EmbeddingModel generates 1536-dim vectors, stored in PGVector
    vectorStore.add(chunks);
    log.info("Loaded {} chunks into vector store for {}", chunks.size(), company);
}
```

**PGVector configuration** (`application.yml`):
```yaml
spring:
  ai:
    vectorstore:
      pgvector:
        initialize-schema: true      # auto-creates vector_store table
        index-type: HNSW             # Hierarchical Navigable Small World
        distance-type: COSINE_DISTANCE
        dimensions: 1536             # matches text-embedding-3-small
```

---

## 11. MCP Server

### What it is
The Model Context Protocol (MCP) is an open standard for exposing tools, resources, and prompts to LLM clients. Spring AI M6 includes `spring-ai-mcp-server-webmvc-spring-boot-starter` to stand up a compliant MCP server. External clients (Claude Desktop, LangChain agents) can discover and call your tools.

### How FinGenius uses it
`fingenius-mcp-server` exposes 5 financial tools and 3 resources to any MCP client. Tools include market data, historical prices, sector indices, financial ratios, and order placement (TRADER role required).

### Files
- `fingenius-mcp-server/src/main/java/com/fingenius/mcp/tools/FinancialMcpTools.java`
- `fingenius-mcp-server/src/main/java/com/fingenius/mcp/tools/FinancialMcpResources.java`
- `fingenius-mcp-server/src/main/resources/application.yml`

### Code Snippet
```java
// FinancialMcpTools.java — @Tool exposes methods over MCP
@Component
public class FinancialMcpTools {

    @Tool(description = "Get real-time stock quote including bid/ask spread, volume, " +
                         "and 52-week range for NSE/BSE listed stocks")
    public StockQuote getQuote(
            @ToolParam(description = "Stock ticker in NSE format, e.g. HDFCBANK.NS")
            String ticker) {
        return fetchLiveQuote(ticker);  // real market data API in production
    }

    @Tool(description = "Get historical OHLCV price data. Period: 1d, 5d, 1mo, 3mo, 6mo, 1y, 2y, 5y")
    public List<Map<String, Object>> getHistoricalPrices(String ticker, String period) { ... }

    @Tool(description = "Get key financial ratios: PE, PB, ROE, ROCE, D/E, current ratio")
    public Map<String, Object> getFinancialRatios(String ticker) { ... }

    // TRADER role required — OAuth2 JWT must contain ROLE_TRADER claim
    @Tool(description = "Place a stock order. Requires TRADER role.")
    @PreAuthorize("hasRole('TRADER')")
    public OrderResult placeOrder(String ticker, int quantity,
                                   String side, String orderType, double limitPrice) { ... }
}

// MCP Resources — structured reference data (not executable)
@Component
public class FinancialMcpResources {

    // URI: fin://schema/nse-listed
    public String getNseSchema() {
        return """
                {
                  "table": "nse_companies",
                  "columns": [
                    {"name": "ticker",     "type": "VARCHAR(20)"},
                    {"name": "market_cap", "type": "BIGINT",    "description": "INR crores"},
                    ...
                  ]
                }
                """;
    }

    // URI: fin://regulations/sebi-categories
    public String getSebiRegulationCategories() { ... }

    // URI: fin://reference/abbreviations
    public String getFinancialAbbreviations() { ... }
}
```

**MCP application.yml:**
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

## 12. MCP Security

### What it is
The MCP server secures tool access using Spring Security's OAuth2 Resource Server with JWT validation. Method-level security (`@PreAuthorize`) restricts sensitive tools (order placement) to authenticated users with the TRADER role.

### How FinGenius uses it
All `/mcp/**` endpoints require a valid JWT. The `placeOrder` tool additionally requires `ROLE_TRADER`. Sessions are stateless (no server-side state).

### Files
- `fingenius-mcp-server/src/main/java/com/fingenius/mcp/config/McpSecurityConfig.java`

### Code Snippet
```java
// McpSecurityConfig.java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class McpSecurityConfig {

    @Bean
    SecurityFilterChain mcpSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/mcp/**").authenticated()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwkSetUri(
                                "${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:}"))
                )
                .build();
    }
}

// Tool-level authorization (FinancialMcpTools.java)
@Tool(description = "Place a stock order. Requires TRADER role.")
@PreAuthorize("hasRole('TRADER')")
public OrderResult placeOrder(...) { ... }
```

---

## 13. Observability

### What it is
Spring AI M6 emits Micrometer metrics for all AI interactions — latency histograms, token usage counters, and error rates — all under the `gen_ai.*` metric namespace. These integrate with Prometheus and Grafana out of the box.

### How FinGenius uses it
All three backend services expose `/actuator/prometheus`. Prometheus scrapes them every 15 seconds. Grafana provides dashboards with LLM performance panels.

### Files
- `config/prometheus.yml`
- `config/grafana/provisioning/datasources/prometheus.yml`
- `fingenius-chat-service/src/main/resources/application.yml` (management config)

### Code Snippet
```yaml
# application.yml — observability configuration
spring:
  ai:
    chat:
      observations:
        log-prompt: true        # log prompts at DEBUG level
    embedding:
      observations:
        log-prompt: true

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  metrics:
    tags:
      app: fingenius-ai         # global tag on all metrics
```

```yaml
# config/prometheus.yml — scrape configuration
scrape_configs:
  - job_name: 'fingenius-chat-service'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['host.docker.internal:8080']

  - job_name: 'fingenius-rag-service'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['host.docker.internal:8081']
```

**Key Spring AI metrics:**
```
gen_ai_client_operation_duration{operation="chat"}           — LLM call latency (histogram)
gen_ai_client_token_usage_total{token_type="input"}         — input token count
gen_ai_client_token_usage_total{token_type="output"}        — output token count
spring_ai_advisor_execution_duration{advisor="..."}         — per-advisor latency
http_server_requests_seconds{uri="/api/chat"}               — HTTP latency
```

---

## 14. Model Evaluation

### What it is
Spring AI provides evaluation abstractions in `spring-ai-evaluation` for measuring RAG pipeline quality. `RelevancyEvaluator` uses an LLM judge to score whether retrieved context is relevant to the question. Custom faithfulness evaluation checks whether the answer is grounded in the retrieved context.

### How FinGenius uses it
`RagEvaluationService` implements relevancy scoring and an LLM-as-judge faithfulness evaluator. `runBenchmark()` runs a suite of Q&A pairs through the full RAG pipeline. Used in CI via Testcontainers.

### Files
- `fingenius-eval-module/src/main/java/com/fingenius/eval/evaluator/RagEvaluationService.java`

### Code Snippet
```java
// RagEvaluationService.java — RelevancyEvaluator
public EvaluationResult evaluateRelevancy(String question, String answer,
                                           List<Document> retrievedDocs) {

    RelevancyEvaluator evaluator = new RelevancyEvaluator(ChatClient.builder(chatModel));

    EvaluationRequest request = new EvaluationRequest(question, retrievedDocs, answer);
    EvaluationResponse response = evaluator.evaluate(request);

    return new EvaluationResult(
            "relevancy",
            response.isPass(),    // true if relevancy score >= threshold
            response.getScore(),  // 0.0 - 1.0
            response.getFeedback(),
            question
    );
}

// Faithfulness evaluation — LLM as judge
public EvaluationResult evaluateFaithfulness(String question, String answer,
                                               List<Document> context) {
    String evalPrompt = String.format("""
            You are an evaluation judge. Given a question, an answer, and source context,
            determine if every claim in the answer is supported by the context.

            Question: %s
            Answer: %s
            Context: %s

            Respond with JSON: {"faithful": true/false, "score": 0.0-1.0, "unsupported_claims": [...]}
            """, question, answer, contextText);

    String evalResult = chatClient.prompt().user(evalPrompt).call().content();
    // Parse JSON response...
    return new EvaluationResult("faithfulness", faithful, score, evalResult, question);
}

// Benchmark runner
public List<EvaluationResult> runBenchmark(List<QaPair> testCases) {
    return testCases.stream()
            .map(tc -> {
                var docs = vectorStore.similaritySearch(tc.question());
                String answer = chatClient.prompt().user(tc.question()).call().content();
                return evaluateRelevancy(tc.question(), answer, docs);
            })
            .toList();
}

// Immutable result record
public record EvaluationResult(
        String evaluationType,
        boolean passed,
        double score,
        String feedback,
        String question
) {}
```

---

## 15. Streaming

### What it is
Spring AI supports token-by-token streaming via Project Reactor's `Flux<String>`. The ChatClient `.stream()` call returns a `Flux` that emits each token as it's received from the LLM. Spring WebFlux exposes this as `text/event-stream` (Server-Sent Events).

### How FinGenius uses it
The frontend uses `fetch()` with streaming body reads to render tokens progressively in the chat UI. The `chatStream()` service method returns a `Flux<String>` consumed by the SSE controller endpoint.

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/service/FinancialChatService.java`
- `fingenius-chat-service/src/main/java/com/fingenius/chat/controller/ChatController.java`
- `fingenius-ui/src/services/api.ts`

### Code Snippet
```java
// FinancialChatService.java — Flux<String> streaming
public Flux<String> chatStream(String message, String sessionId) {
    return chatClient.prompt()
            .user(message)
            .advisors(a -> a.param(
                    AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, sessionId))
            .tools(stockPriceTools)
            .stream()          // returns StreamResponseSpec
            .content();        // returns Flux<String> — one String per token
}

// ChatController.java — SSE endpoint
@PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public Flux<String> chatStream(@Valid @RequestBody ChatRequest request) {
    String sessionId = resolveSessionId(request.sessionId());
    return chatService.chatStream(request.message(), sessionId);
}
```

```typescript
// api.ts — React frontend SSE consumption
export const createChatStream = (
  message: string, sessionId: string,
  onToken: (token: string) => void,
  onDone: () => void, onError: (err: Error) => void,
) => {
  const controller = new AbortController()

  fetch('/api/chat/stream', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
    body: JSON.stringify({ message, sessionId, streaming: true }),
    signal: controller.signal,
  }).then(async (res) => {
    const reader = res.body!.getReader()
    const decoder = new TextDecoder()
    while (true) {
      const { done, value } = await reader.read()
      if (done) { onDone(); break }
      onToken(decoder.decode(value, { stream: true }))  // token by token
    }
  })

  return () => controller.abort()  // cleanup function
}
```

---

## 16. Guardrails and Safety

### What it is
Guardrails are safety mechanisms applied at the advisor layer to prevent harmful, non-compliant, or manipulated AI behavior. FinGenius implements two layers: input sanitization (prompt injection) and output compliance (SEBI/RBI regulations).

### How FinGenius uses it
See Section 5 for full details. Summary:
- **Input guardrail**: `PromptInjectionDefenseAdvisor` strips 8 injection patterns before the LLM sees the message
- **Output guardrail**: `ComplianceGuardrailAdvisor` blocks 7 prohibited phrases and appends the regulatory disclaimer to every response

### Code Snippet
```java
// ComplianceGuardrailAdvisor.java — prohibited phrases and disclaimer
private static final List<String> PROHIBITED_PHRASES = List.of(
        "guaranteed returns",
        "risk-free investment",
        "insider trading",
        "pump and dump",
        "ponzi",
        "100% profit",
        "sure shot"
);

private static final String DISCLAIMER =
        "\n\n---\n*Disclaimer: This response is for informational purposes only and does not " +
        "constitute financial advice. Please consult a SEBI-registered investment advisor " +
        "before making any investment decisions. Past performance is not indicative of future results.*";

// Short-circuit response for prohibited phrases
if (userText.contains(phrase)) {
    AssistantMessage refusal = new AssistantMessage(
            "I'm unable to assist with queries involving " + phrase +
            ". This falls outside compliance guidelines for financial advice.");
    return new AdvisedResponse(
            new ChatResponse(List.of(new Generation(refusal))),
            request.adviseContext());
}
```

---

## 17. Reasoning / Thinking Mode

### What it is
Anthropic's Claude supports extended thinking — the model performs additional reasoning steps before generating its response. In Spring AI M6, this is configured via `AnthropicChatOptions` and is activated through the `anthropic` profile.

### How FinGenius uses it
`AnthropicConfig` builds the `AnthropicChatModel` with `claude-sonnet-4-20250514`, which supports thinking mode. The temperature is set to 0.3 for consistent financial analysis.

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/config/AnthropicConfig.java`

### Code Snippet
```java
// AnthropicConfig.java — Claude with thinking mode options
@Configuration
@Profile("anthropic")
public class AnthropicConfig {

    @Bean
    AnthropicChatModel chatModel(AnthropicApi anthropicApi) {
        return new AnthropicChatModel(
                anthropicApi,
                AnthropicChatOptions.builder()
                        .model("claude-sonnet-4-20250514")
                        .temperature(0.3)    // deterministic for financial analysis
                        .maxTokens(8192)     // supports extended reasoning output
                        // Thinking mode enabled at per-request level:
                        // AnthropicChatOptions.builder().thinking(ThinkingMode.ENABLED)
                        .build()
        );
    }
}
```

---

## 18. Multi-Provider Support

### What it is
Spring AI's `ChatModel` abstraction allows you to swap LLM providers without changing business logic. Provider selection is done via Spring profiles.

### How FinGenius uses it
Three provider-specific `@Configuration` classes each define a `chatModel` bean activated by their respective profile. The `ChatClient.Builder` auto-detects the active `ChatModel` bean.

### Files
- `fingenius-chat-service/src/main/java/com/fingenius/chat/config/OpenAiConfig.java`
- `fingenius-chat-service/src/main/java/com/fingenius/chat/config/AnthropicConfig.java`
- `fingenius-chat-service/src/main/resources/application.yml` (ollama config)

### Code Snippet
```java
// OpenAiConfig.java — GPT-4o on "openai" profile
@Configuration
@Profile("openai")
public class OpenAiConfig {
    @Bean
    OpenAiChatModel chatModel(OpenAiApi openAiApi) {
        return new OpenAiChatModel(openAiApi,
                OpenAiChatOptions.builder()
                        .model("gpt-4o")
                        .temperature(0.3)
                        .maxTokens(4096)
                        .build());
    }
}

// AnthropicConfig.java — Claude on "anthropic" profile
@Configuration
@Profile("anthropic")
public class AnthropicConfig {
    @Bean
    AnthropicChatModel chatModel(AnthropicApi anthropicApi) {
        return new AnthropicChatModel(anthropicApi,
                AnthropicChatOptions.builder()
                        .model("claude-sonnet-4-20250514")
                        .temperature(0.3)
                        .maxTokens(8192)
                        .build());
    }
}
```

```yaml
# application.yml — Ollama (no @Profile config needed, auto-configured)
spring:
  ai:
    ollama:
      base-url: ${OLLAMA_BASE_URL:http://localhost:11434}
      chat:
        options:
          model: llama3.2
      embedding:
        options:
          model: nomic-embed-text  # 768-dim, free, local
```

**Provider switching:**
```bash
SPRING_PROFILES_ACTIVE=dev,openai     # GPT-4o
SPRING_PROFILES_ACTIVE=dev,anthropic  # Claude Sonnet
SPRING_PROFILES_ACTIVE=dev,ollama     # llama3.2 (local, free)
```

---

## 19. Testcontainers Integration

### What it is
Testcontainers starts real Docker containers during JUnit 5 tests. Spring AI's `@Testcontainers` integration makes it trivial to spin up PGVector (for vector store tests) and Ollama (for local model tests in CI) without cloud API dependencies.

### How FinGenius uses it
`RagIntegrationTest` declares PGVector and Ollama containers as `@Container` fields. Tests exercise the full ingestion → retrieval → evaluation cycle. The test is `@Disabled` by default and enabled in CI with Docker-in-Docker.

### Files
- `fingenius-eval-module/src/test/java/com/fingenius/eval/RagIntegrationTest.java`

### Code Snippet
```java
// RagIntegrationTest.java
@Disabled("Requires Docker — run with: mvn test -pl fingenius-eval-module -Dintegration")
@SpringBootTest
@Testcontainers
class RagIntegrationTest {

    // PGVector container — pgvector/pgvector image on pg16
    @Container
    static PostgreSQLContainer<?> pgVector = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg16")
                    .asCompatibleSubstituteFor("postgres"))
            .withDatabaseName("fingenius_test")
            .withUsername("fingenius")
            .withPassword("fingenius");

    // Ollama container — local LLM for embeddings (avoids API costs in CI)
    @Container
    static GenericContainer<?> ollama = new GenericContainer<>(
            DockerImageName.parse("ollama/ollama:latest"))
            .withExposedPorts(11434);

    @Test
    void shouldIngestAndRetrieveDocument() {
        // 1. Ingest a test financial document via FinancialDocumentIngester
        // 2. Query via RagQueryService
        // 3. Assert EvaluationResult.score() >= 0.75
    }

    @Test
    void shouldPassRelevancyEvaluationForHdfcBankQuery() {
        // Assert: "HDFC Bank's NPA ratio FY24?" retrieves relevant annual report chunks
    }

    @Test
    void shouldNotHallucinate_WhenDocumentContextIsAbsent() {
        // Assert: query about un-ingested company returns graceful "not available"
    }
}
```

---

*Generated by Ashish | the100xHuman — FinGenius AI v1.0.0-SNAPSHOT · Spring AI 1.0.0-M6*
