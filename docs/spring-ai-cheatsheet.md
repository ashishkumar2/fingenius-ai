# Spring AI 1.0.0-M6 — Quick Reference Cheatsheet

> **Author:** Ashish | the100xHuman
> **Purpose:** Concise API reference for Spring AI M6 — key classes, builder patterns, advisor ordering, RAG configuration, tool calling, and interview talking points.
> All examples are drawn directly from the FinGenius AI codebase.

---

## Table of Contents

1. [Dependency Setup (Maven BOM)](#1-dependency-setup-maven-bom)
2. [ChatClient — The Core API](#2-chatclient--the-core-api)
3. [ChatModel Providers](#3-chatmodel-providers)
4. [Prompt Templates](#4-prompt-templates)
5. [Structured Output](#5-structured-output)
6. [Tool / Function Calling](#6-tool--function-calling)
7. [Advisor API](#7-advisor-api)
8. [Advisor Chain Ordering Reference](#8-advisor-chain-ordering-reference)
9. [Chat Memory](#9-chat-memory)
10. [RAG — Simple vs Modular](#10-rag--simple-vs-modular)
11. [ETL Pipeline](#11-etl-pipeline)
12. [PGVector Configuration](#12-pgvector-configuration)
13. [MCP Server](#13-mcp-server)
14. [Model Evaluation](#14-model-evaluation)
15. [Observability](#15-observability)
16. [Streaming](#16-streaming)
17. [Key Classes Quick Reference](#17-key-classes-quick-reference)
18. [Interview Q&A](#18-interview-qa)

---

## 1. Dependency Setup (Maven BOM)

```xml
<!-- Parent POM — import both BOMs -->
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-dependencies</artifactId>
      <version>3.4.1</version>
      <type>pom</type><scope>import</scope>
    </dependency>
    <dependency>
      <groupId>org.springframework.ai</groupId>
      <artifactId>spring-ai-bom</artifactId>
      <version>1.0.0-M6</version>          <!-- milestone — needs Spring repo -->
      <type>pom</type><scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<!-- Required repository for milestone releases -->
<repositories>
  <repository>
    <id>spring-milestones</id>
    <url>https://repo.spring.io/milestone</url>
  </repository>
</repositories>
```

**Starter dependencies (version managed by BOM):**
```xml
<!-- LLM providers -->
spring-ai-openai-spring-boot-starter
spring-ai-anthropic-spring-boot-starter
spring-ai-ollama-spring-boot-starter

<!-- Vector stores -->
spring-ai-pgvector-store-spring-boot-starter

<!-- Document readers -->
spring-ai-tika-document-reader                 <!-- Apache Tika -->

<!-- MCP Server -->
spring-ai-mcp-server-webmvc-spring-boot-starter

<!-- Evaluation -->
spring-ai-evaluation                           <!-- RelevancyEvaluator etc. -->
```

---

## 2. ChatClient — The Core API

```java
// ─── Build the ChatClient bean ────────────────────────────────────────────
@Bean
ChatClient financialChatClient(ChatClient.Builder builder,
                                ChatMemory memory,
                                VectorStore vectorStore) {
    return builder
        .defaultSystem("You are FinGenius, an AI financial advisor...")
        .defaultAdvisors(
            new PromptInjectionDefenseAdvisor(),          // custom, order -100
            MessageChatMemoryAdvisor.builder(memory).build(),
            QuestionAnswerAdvisor.builder(vectorStore).build(),
            new ComplianceGuardrailAdvisor(),              // custom, order 100
            new SimpleLoggerAdvisor()
        )
        .build();
}

// ─── Synchronous call (blocking) ──────────────────────────────────────────
String response = chatClient.prompt()
    .user("What is the PE of HDFCBANK?")
    .call()
    .content();                                // String

ChatResponse fullResponse = chatClient.prompt()
    .user("Analyze TCS")
    .call()
    .chatResponse();                           // full ChatResponse with metadata

// ─── Streaming (non-blocking, Flux) ───────────────────────────────────────
Flux<String> tokens = chatClient.prompt()
    .user("Give me detailed sector analysis")
    .stream()
    .content();                                // Flux<String>

// ─── Per-request advisor parameter injection ──────────────────────────────
chatClient.prompt()
    .user(message)
    .advisors(a -> a.param(
        AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY,
        sessionId))                            // route memory to session
    .tools(stockPriceTools)                    // register tools at call time
    .call()
    .content();

// ─── ChatClient.Builder autoconfigured by Spring Boot ─────────────────────
// Just inject ChatClient.Builder — Spring AI wires the underlying ChatModel
```

---

## 3. ChatModel Providers

```java
// ─── OpenAI ───────────────────────────────────────────────────────────────
@Bean
@Profile("openai")
OpenAiChatModel chatModel(OpenAiApi openAiApi) {
    return new OpenAiChatModel(openAiApi,
        OpenAiChatOptions.builder()
            .model("gpt-4o")              // or gpt-4o-mini
            .temperature(0.3)
            .maxTokens(4096)
            .build());
}

// ─── Anthropic Claude ─────────────────────────────────────────────────────
@Bean
@Profile("anthropic")
AnthropicChatModel chatModel(AnthropicApi anthropicApi) {
    return new AnthropicChatModel(anthropicApi,
        AnthropicChatOptions.builder()
            .model("claude-sonnet-4-20250514")
            .temperature(0.3)
            .maxTokens(8192)              // extended thinking needs high limit
            .build());
}

// ─── Ollama (local) ───────────────────────────────────────────────────────
// No @Bean needed — auto-configured from application.yml:
// spring.ai.ollama.chat.options.model: llama3.2

// ─── application.yml ─────────────────────────────────────────────────────
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      chat.options.model: gpt-4o
      chat.options.temperature: 0.3
    anthropic:
      api-key: ${ANTHROPIC_API_KEY}
      chat.options.model: claude-sonnet-4-20250514
    ollama:
      base-url: http://localhost:11434
      chat.options.model: llama3.2
```

---

## 4. Prompt Templates

```java
// ─── PromptTemplate with {variable} placeholders ─────────────────────────
private static final String TEMPLATE = """
    Analyze {ticker} for a {risk_profile} investor.
    Current Price: ₹{price}
    PE Ratio: {pe_ratio}
    Respond in JSON matching the StockAnalysis schema.
    """;

PromptTemplate template = new PromptTemplate(TEMPLATE);

// Render to String
String rendered = template.render(Map.of(
    "ticker",       "HDFCBANK.NS",
    "risk_profile", "moderate",
    "price",        "1620.45",
    "pe_ratio",     "18.5"
));

// Render to Prompt object
Prompt prompt = template.create(Map.of("ticker", "TCS.NS"));

// Use in ChatClient
chatClient.prompt(prompt).call().content();

// ─── System prompt (set once on builder) ─────────────────────────────────
builder.defaultSystem("You are FinGenius, an expert financial AI...")
       .build();

// Or per-request:
chatClient.prompt()
    .system("You are analyzing banking stocks only.")
    .user("Compare HDFC and ICICI")
    .call().content();
```

---

## 5. Structured Output

```java
// ─── Single object (.entity(Class)) ──────────────────────────────────────
// Spring AI:
//   1. Generates JSON schema from the class
//   2. Appends schema to the prompt automatically
//   3. Deserializes LLM JSON response → Java object

StockAnalysis analysis = chatClient.prompt()
    .user("Analyze HDFCBANK.NS for a moderate investor")
    .tools(stockPriceTools)
    .call()
    .entity(StockAnalysis.class);         // auto-mapped record

// The target must be a record or POJO with standard getters:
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

// ─── List of objects (ParameterizedTypeReference) ─────────────────────────
List<StockAnalysis> list = chatClient.prompt()
    .user("Compare TCS, INFY, WIPRO. Return JSON array.")
    .call()
    .entity(new ParameterizedTypeReference<List<StockAnalysis>>() {});

// ─── Map output ───────────────────────────────────────────────────────────
Map<String, Object> map = chatClient.prompt()
    .user("Return stock data for RELIANCE as JSON object")
    .call()
    .entity(new ParameterizedTypeReference<Map<String, Object>>() {});
```

---

## 6. Tool / Function Calling

```java
// ─── Declare tools with @Tool and @ToolParam ──────────────────────────────
@Component
public class StockPriceTools {

    @Tool(description = "Get real-time stock price for NSE/BSE listed company")
    public StockQuote getStockPrice(
            @ToolParam(description = "NSE ticker, e.g. HDFCBANK.NS, TCS.NS")
            String ticker) {
        return fetchQuote(ticker);    // return value auto-serialized to JSON
    }

    @Tool(description = "Get user portfolio holdings and P&L")
    public Portfolio getPortfolio(
            @ToolParam(description = "User ID") String userId) {
        return fetchPortfolio(userId);
    }

    @Tool(description = "Place a MARKET, LIMIT, or SL stock order")
    public OrderResult placeOrder(
            @ToolParam(description = "NSE ticker") String ticker,
            @ToolParam(description = "Number of shares") int quantity,
            @ToolParam(description = "BUY or SELL") String side,
            @ToolParam(description = "MARKET, LIMIT, or SL") String orderType) {
        return broker.place(ticker, quantity, side, orderType);
    }
}

// ─── Register tools at call time ──────────────────────────────────────────
chatClient.prompt()
    .user("What is the current price of TCS and should I buy it?")
    .tools(stockPriceTools)           // Spring AI introspects @Tool methods
    .call()
    .content();

// ─── How it works internally ──────────────────────────────────────────────
// 1. Spring AI sends tool schemas to LLM with the initial request
// 2. LLM responds with: {"role":"assistant","tool_calls":[{"name":"getStockPrice","arguments":{"ticker":"TCS.NS"}}]}
// 3. Spring AI invokes the Java method, gets the result
// 4. Spring AI sends tool result back to LLM
// 5. LLM generates final answer using tool result
// (This loop can repeat multiple times in one call)
```

---

## 7. Advisor API

```java
// ─── Implement CallAroundAdvisor ──────────────────────────────────────────
@Component
public class MyAdvisor implements CallAroundAdvisor {

    @Override
    public AdvisedResponse aroundCall(AdvisedRequest request,
                                       CallAroundAdvisorChain chain) {
        // PRE-PROCESSING: modify request before LLM call
        String sanitized = sanitize(request.userText());
        AdvisedRequest modified = AdvisedRequest.from(request)
                .userText(sanitized)
                .build();

        // Call the next advisor (or LLM if this is last in chain)
        AdvisedResponse response = chain.nextAroundCall(modified);

        // POST-PROCESSING: modify response after LLM call
        return appendDisclaimer(response);
    }

    @Override public String getName()  { return "MyAdvisor"; }
    @Override public int getOrder()    { return 50; }
}

// ─── Mutate the request (immutable builder pattern) ───────────────────────
AdvisedRequest modified = AdvisedRequest.from(originalRequest)
    .userText("Modified: " + originalRequest.userText())
    .systemText("Additional system context")
    .build();

// ─── Short-circuit (return early without calling LLM) ────────────────────
return new AdvisedResponse(
    new ChatResponse(List.of(new Generation(new AssistantMessage("Blocked")))),
    request.adviseContext()
);

// ─── Access advisor context (shared Map across advisors) ─────────────────
Map<String, Object> ctx = request.adviseContext();
ctx.put("myKey", "myValue");    // share data across advisors in chain
```

---

## 8. Advisor Chain Ordering Reference

```
Order -100   PromptInjectionDefenseAdvisor   FIRST — sanitize input
Order 0      MessageChatMemoryAdvisor        load/save conversation history
Order 0      QuestionAnswerAdvisor           embed + retrieve + inject RAG context
Order 100    ComplianceGuardrailAdvisor      block phrases, append disclaimer
Order MAX    SimpleLoggerAdvisor             LAST — log full request+response

Request flows DOWN the chain (pre-processing)
Response flows UP the chain (post-processing)
```

**Ordering rules:**
- Lower `getOrder()` = runs FIRST (earlier pre-processing, later post-processing)
- Use negative values to run before built-in advisors (which use 0)
- `SimpleLoggerAdvisor` uses `Integer.MAX_VALUE` — always runs last

**Built-in advisor order values:**

| Advisor | Order | Package |
|---|---|---|
| `SimpleLoggerAdvisor` | `Integer.MAX_VALUE` | `spring-ai-core` |
| `MessageChatMemoryAdvisor` | 0 | `spring-ai-core` |
| `QuestionAnswerAdvisor` | 0 | `spring-ai-advisors-vector-store` |
| `RetrievalAugmentationAdvisor` | 0 | `spring-ai-advisors-vector-store` |

---

## 9. Chat Memory

```java
// ─── InMemoryChatMemory (dev) ─────────────────────────────────────────────
@Bean @Profile("dev")
ChatMemory inMemoryChatMemory() {
    return new InMemoryChatMemory();
    // ConcurrentHashMap<conversationId, List<Message>>
    // Lost on restart — use only for development
}

// ─── JDBC Chat Memory (prod) ──────────────────────────────────────────────
@Bean @Profile("prod")
ChatMemory jdbcChatMemory(JdbcTemplate jdbcTemplate) {
    return new JdbcChatMemory(jdbcTemplate);
    // Persists to spring_ai_chat_memory table
    // Survives restarts, supports clustering
}

// ─── Wire into ChatClient ─────────────────────────────────────────────────
MessageChatMemoryAdvisor.builder(chatMemory)
    // .maxMessages(20)   // optional: limit history length
    .build()

// ─── Set conversationId at runtime ───────────────────────────────────────
chatClient.prompt()
    .user(message)
    .advisors(a -> a.param(
        AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY,
        "session-uuid-here"))    // each user session gets unique ID
    .call().content();

// ─── Database schema (auto-created by Spring AI) ─────────────────────────
CREATE TABLE spring_ai_chat_memory (
    conversation_id VARCHAR(255) NOT NULL,
    content         TEXT         NOT NULL,
    type            VARCHAR(50)  NOT NULL,   -- USER, ASSISTANT, SYSTEM
    "timestamp"     TIMESTAMP    DEFAULT now()
);
```

---

## 10. RAG — Simple vs Modular

```java
// ═══ SIMPLE RAG: QuestionAnswerAdvisor ════════════════════════════════════

// With default settings (wired in ChatClient bean):
QuestionAnswerAdvisor.builder(vectorStore).build()

// With custom settings (per-request):
var qaAdvisor = QuestionAnswerAdvisor.builder(vectorStore)
    .searchRequest(SearchRequest.builder()
        .similarityThreshold(0.7)          // min cosine similarity (0.0-1.0)
        .topK(5)                           // number of chunks to retrieve
        .filterExpression(                 // metadata filter
            new FilterExpressionBuilder().eq("company", "HDFC Bank").build())
        .build())
    .build();

chatClient.prompt().user(question).advisors(qaAdvisor).call().content();

// ═══ MODULAR RAG: RetrievalAugmentationAdvisor ════════════════════════════

var ragAdvisor = RetrievalAugmentationAdvisor.builder()
    // STEP 1: Rewrite the query before embedding
    .queryTransformers(
        RewriteQueryTransformer.builder()
            .chatClientBuilder(ChatClient.builder(chatModel))
            .build()
        // "What was HDFC's NPA?" →
        // "HDFC Bank gross non-performing assets percentage FY2024"
    )
    // STEP 2: Retrieve with the rewritten query
    .documentRetriever(
        VectorStoreDocumentRetriever.builder()
            .similarityThreshold(0.5)      // wider net (query is now better)
            .topK(8)                       // more context
            .vectorStore(vectorStore)
            .filterExpression(filterExpression)
            .build()
    )
    .build();

chatClient.prompt().user(question).advisors(ragAdvisor).call().content();

// ═══ METADATA FILTER PATTERNS ════════════════════════════════════════════

// Single field equality
var filter = new FilterExpressionBuilder().eq("company", "TCS").build();

// AND condition
var filter = new FilterExpressionBuilder()
    .and(
        new FilterExpressionBuilder().eq("company", "HDFC Bank"),
        new FilterExpressionBuilder().eq("docType", "annual_report")
    ).build();

// OR condition
var filter = new FilterExpressionBuilder()
    .or(
        new FilterExpressionBuilder().eq("fiscalYear", "FY24"),
        new FilterExpressionBuilder().eq("fiscalYear", "FY25")
    ).build();
```

---

## 11. ETL Pipeline

```java
// ─── EXTRACT: TikaDocumentReader ─────────────────────────────────────────
TikaDocumentReader reader = new TikaDocumentReader(resource);
// Supports: PDF, DOCX, XLSX, PPTX, HTML, TXT, ODF, RTF, ...
List<Document> rawDocs = reader.read();

// ─── TRANSFORM: TokenTextSplitter ────────────────────────────────────────
TokenTextSplitter splitter = new TokenTextSplitter(
    800,    // chunkSize  — tokens per chunk (default 800)
    200,    // overlap    — tokens shared between adjacent chunks
    5,      // minChunk   — discard chunks smaller than this
    10000,  // maxChunks  — ceiling per document
    true    // keepSeparator
);
List<Document> chunks = splitter.apply(rawDocs);

// ─── ENRICH: Add metadata ─────────────────────────────────────────────────
chunks.forEach(chunk -> {
    chunk.getMetadata().put("company",    "HDFC Bank");
    chunk.getMetadata().put("docType",    "annual_report");
    chunk.getMetadata().put("fiscalYear", "FY24");
    chunk.getMetadata().put("source",     filename);
    chunk.getMetadata().put("ingestedAt", Instant.now().toString());
});

// ─── LOAD: PGVector ───────────────────────────────────────────────────────
vectorStore.add(chunks);
// Spring AI calls EmbeddingModel for each chunk, stores in vector_store table

// ─── Document record structure ────────────────────────────────────────────
// org.springframework.ai.document.Document
//   String id           — UUID
//   String text         — chunk content
//   Map<String,Object> metadata  — any key-value pairs
//   List<Media> media   — optional binary content
```

---

## 12. PGVector Configuration

```yaml
# application.yml
spring:
  ai:
    vectorstore:
      pgvector:
        initialize-schema: true          # auto-create vector_store table
        index-type: HNSW                 # HNSW (fast) or IVFFLAT (memory-efficient)
        distance-type: COSINE_DISTANCE   # COSINE_DISTANCE or EUCLIDEAN_DISTANCE
        dimensions: 1536                 # must match EmbeddingModel output:
                                         # text-embedding-3-small → 1536
                                         # text-embedding-ada-002 → 1536
                                         # nomic-embed-text       → 768
                                         # all-minilm             → 384
```

```sql
-- Auto-created table structure
CREATE TABLE vector_store (
    id        UUID    DEFAULT gen_random_uuid() PRIMARY KEY,
    content   TEXT,
    metadata  JSON,
    embedding vector(1536)                -- dimension = configured value
);
CREATE INDEX ON vector_store USING hnsw (embedding vector_cosine_ops);
```

**HNSW vs IVFFLAT:**
| | HNSW | IVFFLAT |
|---|---|---|
| Query speed | Fast | Moderate |
| Build speed | Slow | Fast |
| Memory | High | Lower |
| Accuracy | Higher | Lower |
| Use case | Production | Development |

---

## 13. MCP Server

```yaml
# pom.xml dependency
<dependency>
  <groupId>org.springframework.ai</groupId>
  <artifactId>spring-ai-mcp-server-webmvc-spring-boot-starter</artifactId>
</dependency>

# application.yml
spring:
  ai:
    mcp:
      server:
        name: fingenius-financial-mcp
        version: 1.0.0
        description: "FinGenius Financial Intelligence MCP Server"
        sse-message-endpoint: /mcp/message
```

```java
// ─── MCP Tools (same @Tool annotations as ChatClient tools) ──────────────
@Component
public class FinancialMcpTools {

    @Tool(description = "Get real-time stock quote for NSE listed stocks")
    public StockQuote getQuote(
            @ToolParam(description = "NSE ticker, e.g. HDFCBANK.NS")
            String ticker) {
        return fetchQuote(ticker);
    }

    // Role-protected tool
    @Tool(description = "Place a stock order. Requires TRADER role.")
    @PreAuthorize("hasRole('TRADER')")
    public OrderResult placeOrder(String ticker, int qty, String side, String type, double price) {
        return broker.place(ticker, qty, side, type, price);
    }
}

// ─── MCP Resources (static data the LLM can read) ────────────────────────
// URI pattern: scheme://path/resource
// fin://schema/nse-listed
// fin://regulations/sebi-categories
// Annotated with @McpResource in Spring AI 1.1+

// ─── MCP Protocol flow ────────────────────────────────────────────────────
// 1. Client GET /mcp/sse → opens SSE connection, gets session endpoint
// 2. Client POST /mcp/message { "method": "initialize" } → server sends capabilities
// 3. Client POST /mcp/message { "method": "tools/list" } → server lists @Tool methods
// 4. Client POST /mcp/message { "method": "tools/call", "params": {...} } → invoke tool
// 5. Server returns tool result as JSON
```

---

## 14. Model Evaluation

```java
// ─── RelevancyEvaluator ───────────────────────────────────────────────────
RelevancyEvaluator evaluator = new RelevancyEvaluator(ChatClient.builder(chatModel));

EvaluationRequest request = new EvaluationRequest(
    question,       // the user's question
    retrievedDocs,  // List<Document> returned by vector search
    answer          // the LLM's answer
);

EvaluationResponse response = evaluator.evaluate(request);
response.isPass();      // boolean — did it pass the threshold?
response.getScore();    // double 0.0-1.0
response.getFeedback(); // String — LLM judge's explanation

// ─── LLM-as-Judge (faithfulness) ─────────────────────────────────────────
// Pattern: ask the LLM to evaluate another LLM's output
String evalPrompt = """
    Judge whether the answer is faithful to the context.
    Question: %s
    Answer: %s
    Context: %s

    JSON response: {"faithful": true/false, "score": 0.0-1.0, "issues": [...]}
    """.formatted(question, answer, contextText);

String result = chatClient.prompt().user(evalPrompt).call().content();
// Parse JSON result...

// ─── EvaluationResult record ─────────────────────────────────────────────
public record EvaluationResult(
    String evaluationType,   // "relevancy" | "faithfulness" | "coherence"
    boolean passed,
    double score,
    String feedback,
    String question
) {}
```

---

## 15. Observability

```yaml
# application.yml
spring:
  ai:
    chat:
      observations:
        log-prompt: true          # logs prompts at DEBUG (disable in prod for PII)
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
      app: fingenius-ai
```

**Key metrics emitted by Spring AI:**
```
gen_ai_client_operation_duration_seconds{operation="chat"}       histogram
gen_ai_client_operation_duration_seconds{operation="embedding"}  histogram
gen_ai_client_token_usage_total{token_type="input"}              counter
gen_ai_client_token_usage_total{token_type="output"}             counter
spring_ai_advisor_execution_duration_seconds{advisor_name="..."}  histogram
```

**Prometheus query examples:**
```promql
# Average LLM latency over last 5 min
rate(gen_ai_client_operation_duration_seconds_sum[5m])
  / rate(gen_ai_client_operation_duration_seconds_count[5m])

# Total token consumption per hour
increase(gen_ai_client_token_usage_total{token_type="output"}[1h])

# P99 response latency
histogram_quantile(0.99, rate(gen_ai_client_operation_duration_seconds_bucket[5m]))
```

---

## 16. Streaming

```java
// ─── Server side (Spring WebFlux) ─────────────────────────────────────────
@PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public Flux<String> stream(@RequestBody ChatRequest req) {
    return chatClient.prompt()
        .user(req.message())
        .stream()                          // StreamResponseSpec
        .content();                        // Flux<String> — one token per emission
}

// ─── ChatResponse streaming ────────────────────────────────────────────────
Flux<ChatResponse> responseFlux = chatClient.prompt()
    .user(message)
    .stream()
    .chatResponse();                        // Flux<ChatResponse> with full metadata

// ─── Client side (JavaScript) ─────────────────────────────────────────────
fetch('/api/chat/stream', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', 'Accept': 'text/event-stream' },
  body: JSON.stringify({ message, sessionId })
})
.then(async (res) => {
  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    onToken(decoder.decode(value, { stream: true }))
  }
})

// ─── Streaming with memory and tools ─────────────────────────────────────
// Tools still work with streaming — Spring AI handles tool call iterations
// Memory advisors still work — final message saved after stream completes
Flux<String> stream = chatClient.prompt()
    .user(message)
    .advisors(a -> a.param(CHAT_MEMORY_CONVERSATION_ID_KEY, sessionId))
    .tools(stockPriceTools)
    .stream()
    .content();
```

---

## 17. Key Classes Quick Reference

| Class | Package | Purpose |
|---|---|---|
| `ChatClient` | `spring-ai-core` | Main fluent API for chat interactions |
| `ChatClient.Builder` | `spring-ai-core` | Build and configure `ChatClient` |
| `ChatModel` | `spring-ai-core` | Interface for LLM providers |
| `ChatResponse` | `spring-ai-core` | Full LLM response with metadata |
| `Generation` | `spring-ai-core` | Single completion result |
| `AssistantMessage` | `spring-ai-core` | Assistant message type |
| `PromptTemplate` | `spring-ai-core` | ST4-based parameterized prompts |
| `Prompt` | `spring-ai-core` | Container for messages |
| `Message` | `spring-ai-core` | Base message type (USER, ASSISTANT, SYSTEM, TOOL) |
| `CallAroundAdvisor` | `spring-ai-core` | Interface for custom advisor (blocking) |
| `StreamAroundAdvisor` | `spring-ai-core` | Interface for custom advisor (streaming) |
| `AdvisedRequest` | `spring-ai-core` | Immutable request in advisor chain |
| `AdvisedResponse` | `spring-ai-core` | Immutable response in advisor chain |
| `CallAroundAdvisorChain` | `spring-ai-core` | Chain traversal via `nextAroundCall()` |
| `MessageChatMemoryAdvisor` | `spring-ai-core` | Built-in memory advisor |
| `QuestionAnswerAdvisor` | `spring-ai-advisors-vector-store` | Built-in simple RAG advisor |
| `RetrievalAugmentationAdvisor` | `spring-ai-advisors-vector-store` | Built-in modular RAG advisor |
| `SimpleLoggerAdvisor` | `spring-ai-core` | Built-in logging advisor |
| `ChatMemory` | `spring-ai-core` | Memory storage abstraction |
| `InMemoryChatMemory` | `spring-ai-core` | In-process memory (dev) |
| `VectorStore` | `spring-ai-core` | Vector database abstraction |
| `Document` | `spring-ai-core` | Text chunk with metadata |
| `TikaDocumentReader` | `spring-ai-tika` | Apache Tika document parser |
| `TokenTextSplitter` | `spring-ai-core` | Token-based text chunker |
| `SearchRequest` | `spring-ai-core` | Vector search parameters |
| `FilterExpressionBuilder` | `spring-ai-core` | Build metadata filter expressions |
| `RewriteQueryTransformer` | `spring-ai-advisors-vector-store` | Pre-retrieval query rewriting |
| `VectorStoreDocumentRetriever` | `spring-ai-advisors-vector-store` | Configurable document retriever |
| `RelevancyEvaluator` | `spring-ai-evaluation` | LLM-based relevancy scoring |
| `EvaluationRequest` | `spring-ai-evaluation` | Input to evaluator |
| `EvaluationResponse` | `spring-ai-evaluation` | Evaluator output (pass, score, feedback) |
| `OpenAiChatOptions` | `spring-ai-openai` | OpenAI-specific chat options |
| `AnthropicChatOptions` | `spring-ai-anthropic` | Anthropic-specific chat options |
| `AbstractChatMemoryAdvisor` | `spring-ai-core` | Base class for memory advisors |
| `ParameterizedTypeReference` | Spring Core | Generic type reference for `.entity()` |

---

## 18. Interview Q&A

**Q: What is the advisor chain in Spring AI and how does ordering work?**

The advisor chain is Spring AI's interceptor pattern for `ChatClient` calls. Each advisor implements `CallAroundAdvisor` and can modify the request before it reaches the LLM and the response after the LLM replies. Ordering follows Spring's `Ordered` interface — lower `getOrder()` value runs first during pre-processing and last during post-processing. In FinGenius, `PromptInjectionDefenseAdvisor` runs first at order -100 (sanitizes input), while `ComplianceGuardrailAdvisor` runs at order 100 to append disclaimers after the LLM responds.

---

**Q: What is the difference between QuestionAnswerAdvisor and RetrievalAugmentationAdvisor?**

`QuestionAnswerAdvisor` is the simpler, faster option — it embeds the user's question as-is, does a vector similarity search, and injects retrieved chunks into the prompt. `RetrievalAugmentationAdvisor` is the modular, production-grade version. It supports pluggable query transformers (like `RewriteQueryTransformer` that rewrites the query to improve retrieval precision via an extra LLM call), custom retrievers, and post-processors. Use `QuestionAnswerAdvisor` for straightforward lookups and `RetrievalAugmentationAdvisor` for complex or ambiguous queries.

---

**Q: How does structured output work in Spring AI?**

When you call `.entity(StockAnalysis.class)`, Spring AI:
1. Generates a JSON schema from the Java class/record using Jackson
2. Appends format instructions and the schema to the prompt
3. Sends the augmented prompt to the LLM
4. Deserializes the LLM's JSON response back to the Java type

For generic types like `List<StockAnalysis>`, use `.entity(new ParameterizedTypeReference<List<StockAnalysis>>() {})`.

---

**Q: How does tool/function calling work?**

The LLM does not execute code — it decides *which* tool to call and *what arguments* to pass based on the tool descriptions and the user's intent. Spring AI:
1. Converts `@Tool` methods to JSON schemas and includes them in the API request
2. If the LLM returns a `tool_call` response, Spring AI invokes the Java method
3. The result is sent back to the LLM as a tool result message
4. The LLM uses the result to generate its final answer
This loop can repeat multiple times per user message.

---

**Q: How do you implement a custom advisor in Spring AI?**

Implement `CallAroundAdvisor`:
- Override `aroundCall(AdvisedRequest, CallAroundAdvisorChain)` — call `chain.nextAroundCall(request)` to continue, or return early to short-circuit
- Override `getName()` — unique identifier
- Override `getOrder()` — execution position (lower = first)
- Modify `AdvisedRequest` immutably via `AdvisedRequest.from(request).userText(...).build()`
- Modify `AdvisedResponse` by unwrapping and rewrapping the `ChatResponse`

---

**Q: What is the MCP protocol and how does Spring AI implement it?**

MCP (Model Context Protocol) is an open standard for exposing tools, resources, and prompts to LLM clients. Spring AI implements the MCP server side via `spring-ai-mcp-server-webmvc-spring-boot-starter`. The server exposes:
- **Tools**: `@Tool`-annotated methods that external clients can call
- **Resources**: Static/dynamic data the LLM can read (schemas, reference data)
- **Prompts**: Pre-built prompt templates

Communication is over HTTP/SSE using JSON-RPC 2.0 messages. External clients (Claude Desktop, AI agents) connect via SSE, discover tools via `tools/list`, and invoke them via `tools/call`.

---

**Q: How does RAG prevent hallucinations?**

RAG (Retrieval-Augmented Generation) reduces hallucinations by:
1. **Grounding**: Retrieved document chunks are injected as context — the LLM is instructed to answer from this context only
2. **Source-constrained prompting**: System prompts explicitly say "If information is not in the provided context, say it's not available"
3. **Metadata filtering**: Filter ensures only relevant documents (right company, right year) are retrieved — prevents cross-contamination
4. **Evaluation**: `RelevancyEvaluator` and faithfulness checks measure whether outputs are actually grounded in retrieved context

In FinGenius, the `FinancialPromptTemplates.DOCUMENT_QUERY_TEMPLATE` explicitly instructs: "If the answer is not found in the context, say 'This information is not available in the provided document'".

---

**Q: How do you switch between OpenAI, Anthropic, and Ollama in Spring AI?**

Using Spring profiles with profile-specific `@Bean` definitions:
- `@Profile("openai")` → `OpenAiChatModel` bean with GPT-4o
- `@Profile("anthropic")` → `AnthropicChatModel` bean with Claude
- `@Profile("ollama")` → auto-configured by Spring AI from `application.yml`

The `ChatClient.Builder` receives whichever `ChatModel` bean is active. Business logic in `FinancialChatService` is provider-agnostic — it only uses the `ChatClient` interface.

---

*Cheatsheet by Ashish | the100xHuman — FinGenius AI v1.0.0-SNAPSHOT · Spring AI 1.0.0-M6*
