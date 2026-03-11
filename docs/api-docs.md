# FinGenius AI — REST API Documentation

> **Author:** Ashish | the100xHuman
> **Base URLs:**
> - Chat Service: `http://localhost:8080`
> - RAG Service: `http://localhost:8081`
> - MCP Server: `http://localhost:8082`

---

## Table of Contents

1. [Chat Service API (:8080)](#1-chat-service-api-8080)
   - [POST /api/chat](#11-post-apichat)
   - [POST /api/chat/stream](#12-post-apichatstream)
   - [GET /api/stocks/{ticker}/analyze](#13-get-apistockstickersanalyze)
   - [GET /api/stocks/compare](#14-get-apistockscompare)
   - [GET /api/portfolio/{userId}/review](#15-get-apiportfoliouseridreview)
2. [RAG Service API (:8081)](#2-rag-service-api-8081)
   - [POST /api/rag/ingest](#21-post-apiragingest)
   - [GET /api/rag/query](#22-get-apiragquery)
   - [GET /api/rag/query/advanced](#23-get-apiragqueryadvanced)
   - [GET /api/rag/compare](#24-get-apiragcompare)
3. [MCP Server (:8082)](#3-mcp-server-8082)
   - [GET /mcp/sse](#31-get-mcpsse)
   - [POST /mcp/message](#32-post-mcpmessage)
   - [Tool Reference](#33-mcp-tool-reference)
4. [Common DTOs](#4-common-dtos)
5. [Error Responses](#5-error-responses)
6. [Authentication](#6-authentication)

---

## 1. Chat Service API (:8080)

Base URL: `http://localhost:8080/api`

CORS allowed origins: `http://localhost:5173`, `http://localhost:3000`

---

### 1.1 POST /api/chat

Synchronous AI chat. Returns the complete LLM response in a single JSON object.
The full 5-advisor chain runs: injection defense → memory → RAG → compliance → logger.

**Request:**
```http
POST /api/chat
Content-Type: application/json
```

```json
{
  "message": "What is the current PE ratio of HDFCBANK and is it a good buy for a moderate risk investor?",
  "sessionId": "3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c",
  "userId": "user_12345",
  "streaming": false
}
```

| Field | Type | Required | Description |
|---|---|---|---|
| `message` | String | Yes | User's question or instruction |
| `sessionId` | String | No | Conversation session UUID. If omitted, a new UUID is generated and returned |
| `userId` | String | No | User identifier for portfolio tool lookups |
| `streaming` | Boolean | No | Hint only — use `/api/chat/stream` for actual streaming |

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "response": "Based on the current market data, HDFC Bank (HDFCBANK.NS) is trading at ₹1,620.45 with a PE ratio of 18.5x. For a moderate risk investor, this represents an attractive entry point compared to the banking sector average PE of 21x...\n\n---\n*Disclaimer: This response is for informational purposes only and does not constitute financial advice. Please consult a SEBI-registered investment advisor before making any investment decisions.*",
  "sessionId": "3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c"
}
```

| Field | Type | Description |
|---|---|---|
| `response` | String | Full AI response (includes SEBI disclaimer appended by ComplianceGuardrailAdvisor) |
| `sessionId` | String | Session UUID (echoed or newly generated) — store in frontend for conversation continuity |

**cURL Example:**
```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{
    "message": "What is the current PE ratio of HDFCBANK and is it a good buy?",
    "sessionId": "3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c"
  }'
```

**Follow-up with memory (same sessionId):**
```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{
    "message": "How does it compare to ICICIBANK?",
    "sessionId": "3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c"
  }'
# The LLM remembers HDFCBANK was discussed — MessageChatMemoryAdvisor provides context
```

---

### 1.2 POST /api/chat/stream

Server-Sent Events (SSE) streaming endpoint. Emits tokens progressively as the LLM generates them. Ideal for long-form analysis responses.

**Request:**
```http
POST /api/chat/stream
Content-Type: application/json
Accept: text/event-stream
```

```json
{
  "message": "Give me a comprehensive analysis of the Indian banking sector and the top 5 stocks to watch.",
  "sessionId": "3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c"
}
```

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: text/event-stream
Transfer-Encoding: chunked
```

```
The Indian banking sector
 has shown
 remarkable resilience
 in FY24, with GNPA
 ratios improving to
 3.2% from 5.8% in FY22...

[tokens arrive progressively, one string fragment per chunk]
```

**cURL Example:**
```bash
curl -N -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Accept: text/event-stream" \
  -d '{
    "message": "Explain the impact of RBI rate hikes on banking stocks",
    "sessionId": "test-session-001"
  }'
```

**JavaScript / React Usage:**
```javascript
fetch('/api/chat/stream', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Accept': 'text/event-stream'
  },
  body: JSON.stringify({ message, sessionId })
})
.then(async (res) => {
  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    const token = decoder.decode(value, { stream: true })
    appendToChat(token)  // update UI token by token
  }
})
```

---

### 1.3 GET /api/stocks/{ticker}/analyze

Structured stock analysis. The LLM response is automatically parsed into a strongly-typed `StockAnalysis` JSON object via Spring AI's `.entity()` structured output.

**Request:**
```http
GET /api/stocks/HDFCBANK.NS/analyze?riskProfile=moderate
```

| Parameter | Type | Location | Required | Values |
|---|---|---|---|---|
| `ticker` | String | Path | Yes | NSE ticker, e.g. `HDFCBANK.NS`, `TCS.NS`, `RELIANCE.NS` |
| `riskProfile` | String | Query | No (default: `moderate`) | `conservative`, `moderate`, `aggressive` |

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "ticker": "HDFCBANK.NS",
  "rating": "BUY",
  "targetPrice": 1850.00,
  "confidence": 0.78,
  "risks": [
    "Rising credit costs as RBI tightens unsecured lending norms",
    "NIM compression from high deposit rate competition",
    "Merger integration costs with HDFC Ltd still ongoing"
  ],
  "catalysts": [
    "HDFC merger synergies to materially benefit from FY26 onwards",
    "Retail loan book growth of 18% YoY driven by home loans",
    "Strong CASA ratio of 47% provides low cost of funds advantage"
  ],
  "sector": "Banking",
  "analystSummary": "HDFC Bank remains the preferred large-cap banking pick. At 2.8x FY25E book, it trades at a discount to its 5-year average of 3.5x, offering margin of safety. NIM recovery expected in H2 FY25 as high-cost deposits mature."
}
```

**cURL Example:**
```bash
# Moderate risk (default)
curl "http://localhost:8080/api/stocks/HDFCBANK.NS/analyze"

# Conservative investor analysis
curl "http://localhost:8080/api/stocks/TCS.NS/analyze?riskProfile=conservative"

# Aggressive investor analysis
curl "http://localhost:8080/api/stocks/RELIANCE.NS/analyze?riskProfile=aggressive"
```

---

### 1.4 GET /api/stocks/compare

Compare multiple stocks. Returns a `List<StockAnalysis>` — demonstrates Spring AI's `ParameterizedTypeReference<List<StockAnalysis>>` structured output.

**Request:**
```http
GET /api/stocks/compare?tickers=HDFCBANK.NS,ICICIBANK.NS,KOTAKBANK.NS
```

| Parameter | Type | Location | Required | Description |
|---|---|---|---|---|
| `tickers` | List\<String\> | Query | Yes | Comma-separated list of NSE tickers |

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
[
  {
    "ticker": "HDFCBANK.NS",
    "rating": "BUY",
    "targetPrice": 1850.00,
    "confidence": 0.78,
    "risks": ["NIM compression", "Merger integration costs"],
    "catalysts": ["HDFC merger synergies", "Strong CASA ratio"],
    "sector": "Banking",
    "analystSummary": "Premium franchise with best-in-class asset quality..."
  },
  {
    "ticker": "ICICIBANK.NS",
    "rating": "BUY",
    "targetPrice": 1320.00,
    "confidence": 0.82,
    "risks": ["Retail credit cycle risks", "Succession uncertainty"],
    "catalysts": ["Digital banking leadership", "SME loan growth 22% YoY"],
    "sector": "Banking",
    "analystSummary": "ICICI Bank is executing superbly on its 'Fair to Customer' strategy..."
  },
  {
    "ticker": "KOTAKBANK.NS",
    "rating": "HOLD",
    "targetPrice": 1880.00,
    "confidence": 0.65,
    "risks": ["Management transition post-Uday Kotak", "Expensive valuation at 3.8x book"],
    "catalysts": ["Digital bank 811 crossing 30mn customers", "Premium CASA mix"],
    "sector": "Banking",
    "analystSummary": "Premium valuation limits near-term upside despite strong fundamentals..."
  }
]
```

**cURL Example:**
```bash
# Compare banking stocks
curl "http://localhost:8080/api/stocks/compare?tickers=HDFCBANK.NS,ICICIBANK.NS,KOTAKBANK.NS"

# Compare IT stocks
curl "http://localhost:8080/api/stocks/compare?tickers=TCS.NS,INFY.NS,WIPRO.NS,HCLTECH.NS"
```

---

### 1.5 GET /api/portfolio/{userId}/review

Portfolio review with conversation memory. The LLM uses the `getPortfolio(userId)` tool to fetch holdings, then provides concentration risk analysis and rebalancing suggestions. The response is linked to the sessionId for follow-up questions.

**Request:**
```http
GET /api/portfolio/user_12345/review?sessionId=3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c
```

| Parameter | Type | Location | Required | Description |
|---|---|---|---|---|
| `userId` | String | Path | Yes | User ID to fetch portfolio for |
| `sessionId` | String | Query | No | Session for memory continuity |

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "review": "## Portfolio Review for user_12345\n\n**Total Portfolio Value:** ₹2,54,679\n**Total P&L:** ₹19,523 (+8.32%)\n\n### Concentration Risk Analysis\nYour portfolio is heavily concentrated in 3 stocks across 2 sectors:\n- HDFCBANK.NS: 35.2% allocation (HIGH concentration)\n- TCS.NS: 33.4% allocation (HIGH concentration)\n- RELIANCE.NS: 31.4% allocation (HIGH concentration)\n\n### Sector Gaps\nMissing exposure: Pharma, FMCG, Auto, Energy (non-Reliance)\n\n### Rebalancing Recommendations\n1. Reduce HDFCBANK below 25% by booking partial profits\n2. Add mid-cap diversification: Consider PERSISTENT.NS, POLICYBZR.NS\n3. Add defensive exposure: NESTLEIND.NS or HINDUNILVR.NS\n\n---\n*Disclaimer: This response is for informational purposes only...*",
  "sessionId": "3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c"
}
```

**cURL Example:**
```bash
# Initial portfolio review
curl "http://localhost:8080/api/portfolio/user_12345/review"

# Follow-up with same session (memory preserved)
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{
    "message": "Which of those rebalancing suggestions should I prioritize first?",
    "sessionId": "3f8a2b1c-9e4d-4f7a-8b3c-1d2e5f6a7b8c"
  }'
```

---

## 2. RAG Service API (:8081)

Base URL: `http://localhost:8081/api/rag`

Max file upload size: 50 MB (configurable via `spring.servlet.multipart.max-file-size`)

---

### 2.1 POST /api/rag/ingest

Upload and ingest a financial document into the PGVector store. Supports any format parseable by Apache Tika: PDF, DOCX, XLSX, PPTX, HTML, TXT, etc.

The ETL pipeline runs: TikaDocumentReader → TokenTextSplitter (800 tokens, 200 overlap) → metadata enrichment → PGVector embedding + storage.

**Request:**
```http
POST /api/rag/ingest
Content-Type: multipart/form-data
```

| Field | Type | Required | Description |
|---|---|---|---|
| `file` | File | Yes | The document to ingest (PDF, DOCX, XLSX, HTML, etc.) |
| `company` | String | Yes | Company name for metadata (e.g. `HDFC Bank`) |
| `docType` | String | Yes | Document type: `annual_report`, `rbi_circular`, `sebi_filing`, `earnings_call` |
| `fiscalYear` | String | No (default: `FY25`) | Fiscal year string, e.g. `FY24` |

**Response (success):**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "status": "success",
  "message": "Document ingested successfully",
  "company": "HDFC Bank",
  "docType": "annual_report",
  "filename": "HDFC_Annual_Report_FY24.pdf"
}
```

**Response (error):**
```http
HTTP/1.1 500 Internal Server Error
Content-Type: application/json
```

```json
{
  "status": "error",
  "message": "Failed to parse document: Unsupported format"
}
```

**cURL Examples:**
```bash
# Ingest HDFC Bank Annual Report
curl -X POST http://localhost:8081/api/rag/ingest \
  -F "file=@HDFC_Annual_Report_FY24.pdf" \
  -F "company=HDFC Bank" \
  -F "docType=annual_report" \
  -F "fiscalYear=FY24"

# Ingest RBI circular
curl -X POST http://localhost:8081/api/rag/ingest \
  -F "file=@RBI_Circular_2024_Oct.pdf" \
  -F "company=RBI" \
  -F "docType=rbi_circular" \
  -F "fiscalYear=FY25"

# Ingest Q2 earnings call transcript
curl -X POST http://localhost:8081/api/rag/ingest \
  -F "file=@TCS_Q2FY25_Earnings_Call.docx" \
  -F "company=TCS" \
  -F "docType=earnings_call" \
  -F "fiscalYear=FY25"
```

**Supported `docType` values:**

| Value | Description |
|---|---|
| `annual_report` | Company annual reports, 10-K equivalents |
| `rbi_circular` | Reserve Bank of India policy circulars |
| `sebi_filing` | SEBI disclosures, filings, and circulars |
| `earnings_call` | Quarterly earnings call transcripts |

---

### 2.2 GET /api/rag/query

Simple RAG query using `QuestionAnswerAdvisor`. Searches the vector store with metadata filtering by company (cosine similarity threshold: 0.7, topK: 5).

**Request:**
```http
GET /api/rag/query?question=What+was+HDFC+Bank%27s+NPA+ratio+in+FY24%3F&company=HDFC+Bank
```

| Parameter | Type | Required | Description |
|---|---|---|---|
| `question` | String | Yes | Natural language question |
| `company` | String | Yes | Company name for metadata filter (must match ingested metadata) |

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "answer": "According to the HDFC Bank Annual Report FY24, the Gross Non-Performing Assets (GNPA) ratio stood at 1.24% as of March 31, 2024, compared to 1.12% in FY23. The Net NPA (NNPA) ratio was 0.33%. The bank's overall asset quality remained one of the best in the industry, well below the sector average GNPA of 3.2%.\n\n---\n*Disclaimer: This response is for informational purposes only...*",
  "company": "HDFC Bank"
}
```

**cURL Examples:**
```bash
# NPA query for HDFC Bank
curl "http://localhost:8081/api/rag/query?question=What%20was%20HDFC%20Bank%27s%20NPA%20ratio%20in%20FY24%3F&company=HDFC%20Bank"

# Revenue query for TCS
curl "http://localhost:8081/api/rag/query?question=What%20was%20TCS%20revenue%20growth%20in%20FY24%3F&company=TCS"

# Management guidance
curl "http://localhost:8081/api/rag/query?question=What%20guidance%20did%20management%20give%20for%20FY25%20margins%3F&company=Infosys"
```

---

### 2.3 GET /api/rag/query/advanced

Advanced modular RAG with query rewriting using `RetrievalAugmentationAdvisor` + `RewriteQueryTransformer`. Best for complex, ambiguous, or multi-concept questions. The query is first rewritten into a dense keyword-rich form before embedding and retrieval (similarity threshold: 0.5, topK: 8).

**Request:**
```http
GET /api/rag/query/advanced?question=How+did+HDFC+do+in+terms+of+bad+loans&company=HDFC+Bank&docType=annual_report
```

| Parameter | Type | Required | Description |
|---|---|---|---|
| `question` | String | Yes | Natural language question (can be vague/colloquial) |
| `company` | String | Yes | Company filter |
| `docType` | String | No (default: `annual_report`) | Document type filter |

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "answer": "HDFC Bank's asset quality showed significant improvement in FY24. Gross NPA declined to 1.24% from 1.12% in FY23 (note: post-HDFC merger, the merged entity had higher GNPA initially at 1.34% in Q1FY24 due to HDFC Ltd's legacy book). Net NPA stood at 0.33%. Slippage ratio improved to 0.8%. The bank's provisioning coverage ratio (PCR) remains robust at 74.8%, providing a strong buffer against future credit stress.",
  "company": "HDFC Bank",
  "docType": "annual_report",
  "mode": "modular-rag-with-query-rewriting"
}
```

**cURL Examples:**
```bash
# Colloquial question — query rewriter improves retrieval
curl "http://localhost:8081/api/rag/query/advanced?question=How%20did%20HDFC%20do%20in%20terms%20of%20bad%20loans&company=HDFC%20Bank"

# Earnings call with advanced mode
curl "http://localhost:8081/api/rag/query/advanced?question=What%20did%20management%20say%20about%20AI%20investments&company=TCS&docType=earnings_call"

# Regulatory query
curl "http://localhost:8081/api/rag/query/advanced?question=What%20are%20the%20new%20requirements%20for%20banks%3F&company=RBI&docType=rbi_circular"
```

**When to use Advanced vs Simple RAG:**

| Use Case | Endpoint |
|---|---|
| Precise financial data lookup | `/api/rag/query` (simple) |
| Colloquial or ambiguous questions | `/api/rag/query/advanced` (modular) |
| Multi-concept analysis | `/api/rag/query/advanced` |
| Speed-sensitive queries | `/api/rag/query` (no extra LLM call) |

---

### 2.4 GET /api/rag/compare

Cross-company comparison using RAG. Retrieves context from multiple companies simultaneously (no company filter applied — broader search, topK: 10, threshold: 0.65).

**Request:**
```http
GET /api/rag/compare?question=Which+bank+has+better+asset+quality%3F&companies=HDFC+Bank,ICICI+Bank,Axis+Bank
```

| Parameter | Type | Required | Description |
|---|---|---|---|
| `question` | String | Yes | Comparison question |
| `companies` | List\<String\> | Yes | Comma-separated list of company names (must match ingested metadata) |

**Response:**
```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "answer": "## Banking Sector Asset Quality Comparison (FY24)\n\n**HDFC Bank:** GNPA 1.24% | NNPA 0.33% | PCR 74.8%\nBest asset quality among large private banks. Merger-related slippages stabilised by Q4FY24.\n\n**ICICI Bank:** GNPA 2.16% | NNPA 0.42% | PCR 81.8%\nSignificant improvement from 5.4% GNPA in FY20. Higher PCR provides better buffer.\n\n**Axis Bank:** GNPA 1.28% | NNPA 0.31% | PCR 77.6%\nAlmost on par with HDFC Bank. Benefited from clean-up cycle under CEO Amitabh Chaudhry.\n\n**Verdict:** HDFC Bank leads on absolute GNPA, ICICI Bank has highest PCR providing stronger stress buffer. All three are now well below the PSU bank average GNPA of 5.1%.\n\n---\n*Disclaimer: This response is for informational purposes only...*"
}
```

**cURL Example:**
```bash
# Compare asset quality across banks
curl "http://localhost:8081/api/rag/compare?question=Which%20bank%20has%20better%20asset%20quality%3F&companies=HDFC%20Bank,ICICI%20Bank,Axis%20Bank"

# Compare IT company revenue guidance
curl "http://localhost:8081/api/rag/compare?question=Compare%20FY25%20revenue%20guidance%20given%20by%20management&companies=TCS,Infosys,Wipro"
```

---

## 3. MCP Server (:8082)

The MCP (Model Context Protocol) server allows external AI clients — Claude Desktop, LangChain agents, custom agents — to discover and call FinGenius financial tools over the standardized MCP protocol.

**Base URL:** `http://localhost:8082`

**Authentication:** Bearer JWT token required for all `/mcp/**` endpoints. Obtain from your OAuth2 authorization server (configured at `JWT_JWK_SET_URI`).

---

### 3.1 GET /mcp/sse

SSE endpoint for establishing an MCP session. MCP clients connect here first.

**Request:**
```http
GET /mcp/sse
Authorization: Bearer <jwt-token>
Accept: text/event-stream
```

**Response:**
```
event: endpoint
data: /mcp/message?sessionId=abc123

(connection maintained open — server sends notifications)
```

---

### 3.2 POST /mcp/message

Primary MCP protocol endpoint for sending requests (initialize, tools/list, tools/call, resources/list, resources/read).

**Request (initialize):**
```http
POST /mcp/message?sessionId=abc123
Authorization: Bearer <jwt-token>
Content-Type: application/json
```

```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "method": "initialize",
  "params": {
    "protocolVersion": "2024-11-05",
    "capabilities": {
      "tools": {},
      "resources": {}
    },
    "clientInfo": {
      "name": "claude-desktop",
      "version": "1.0"
    }
  }
}
```

**Response (initialize):**
```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "result": {
    "protocolVersion": "2024-11-05",
    "capabilities": {
      "tools": { "listChanged": true },
      "resources": { "listChanged": true }
    },
    "serverInfo": {
      "name": "fingenius-financial-mcp",
      "version": "1.0.0"
    }
  }
}
```

**Request (tools/list):**
```json
{
  "jsonrpc": "2.0",
  "id": 2,
  "method": "tools/list"
}
```

**Request (tools/call — getQuote):**
```json
{
  "jsonrpc": "2.0",
  "id": 3,
  "method": "tools/call",
  "params": {
    "name": "getQuote",
    "arguments": {
      "ticker": "HDFCBANK.NS"
    }
  }
}
```

**Response (tools/call):**
```json
{
  "jsonrpc": "2.0",
  "id": 3,
  "result": {
    "content": [
      {
        "type": "text",
        "text": "{\"ticker\":\"HDFCBANK.NS\",\"companyName\":\"HDFC Bank Ltd\",\"currentPrice\":1620.45,\"bid\":1619.80,\"ask\":1621.10,\"dayHigh\":1635.00,\"dayLow\":1598.20,\"fiftyTwoWeekHigh\":1794.00,\"fiftyTwoWeekLow\":1363.55,\"peRatio\":18.5,\"volume\":9800000,\"marketCap\":1234567890000.0,\"changePercent\":1.23,\"timestamp\":\"2025-03-11T09:15:00Z\"}"
      }
    ],
    "isError": false
  }
}
```

---

### 3.3 MCP Tool Reference

**Available Tools:**

#### `getQuote`
Get real-time stock quote for NSE/BSE listed stocks.

| Parameter | Type | Description |
|---|---|---|
| `ticker` | String | NSE ticker, e.g. `HDFCBANK.NS`, `TCS.NS` |

Returns: `StockQuote` — currentPrice, bid, ask, dayHigh, dayLow, 52-week range, PE, volume, marketCap, changePercent

#### `getHistoricalPrices`
Get OHLCV (Open/High/Low/Close/Volume) historical price data.

| Parameter | Type | Description |
|---|---|---|
| `ticker` | String | NSE ticker symbol |
| `period` | String | `1d`, `5d`, `1mo`, `3mo`, `6mo`, `1y`, `2y`, `5y` |

Returns: `List<Map>` — date, open, high, low, close, volume

#### `getSectorPerformance`
Get NSE sector index performance for today.

| Parameter | Type | Description |
|---|---|---|
| `sector` | String | `NIFTY50`, `NIFTYBANK`, `NIFTYIT`, `NIFTYPHARMA`, `NIFTYAUTO` |

Returns: `Map` — sector name, current value, changePercent, topGainer, topLoser

#### `getFinancialRatios`
Get key fundamental financial ratios.

| Parameter | Type | Description |
|---|---|---|
| `ticker` | String | NSE ticker symbol |

Returns: `Map` — pe, pb, roe, roce, debtEquity, currentRatio, dividendYield

#### `placeOrder` (TRADER role required)
Place a stock order. Requires the JWT to contain `ROLE_TRADER` claim.

| Parameter | Type | Description |
|---|---|---|
| `ticker` | String | NSE ticker symbol |
| `quantity` | Integer | Number of shares |
| `side` | String | `BUY` or `SELL` |
| `orderType` | String | `MARKET`, `LIMIT`, or `SL` |
| `limitPrice` | Double | Limit price (0 for MARKET orders) |

Returns: `OrderResult` — orderId, status, executedPrice, message

**Available Resources:**

| URI | Description |
|---|---|
| `fin://schema/nse-listed` | NSE company database schema with column definitions |
| `fin://regulations/sebi-categories` | SEBI mutual fund category definitions per Oct 2017 circular |
| `fin://reference/abbreviations` | Common Indian financial market abbreviations (GNPA, PAT, AUM, etc.) |

**cURL Example (tools/call — getFinancialRatios):**
```bash
# First, get a JWT token from your auth server, then:
curl -X POST "http://localhost:8082/mcp/message?sessionId=test123" \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "jsonrpc": "2.0",
    "id": 4,
    "method": "tools/call",
    "params": {
      "name": "getFinancialRatios",
      "arguments": { "ticker": "TCS.NS" }
    }
  }'
```

**Health check (no auth required):**
```bash
curl http://localhost:8082/actuator/health
# {"status":"UP"}
```

---

## 4. Common DTOs

### ChatRequest
```json
{
  "message": "string (required)",
  "sessionId": "string (optional UUID)",
  "userId": "string (optional)",
  "streaming": "boolean (optional hint)"
}
```

### StockAnalysis
```json
{
  "ticker": "string — NSE ticker",
  "rating": "BUY | HOLD | SELL",
  "targetPrice": "double — 12-month target in INR",
  "confidence": "double — 0.0 to 1.0",
  "risks": ["string array — minimum 3 risk factors"],
  "catalysts": ["string array — minimum 3 growth catalysts"],
  "sector": "string — NSE sector name",
  "analystSummary": "string — narrative investment thesis"
}
```

### StockQuote
```json
{
  "ticker": "string",
  "companyName": "string",
  "currentPrice": "double — INR",
  "bid": "double",
  "ask": "double",
  "dayHigh": "double",
  "dayLow": "double",
  "fiftyTwoWeekHigh": "double",
  "fiftyTwoWeekLow": "double",
  "peRatio": "double",
  "volume": "long",
  "marketCap": "double — INR",
  "changePercent": "double",
  "timestamp": "ISO-8601 instant"
}
```

### Portfolio
```json
{
  "userId": "string",
  "holdings": [
    {
      "ticker": "string",
      "companyName": "string",
      "quantity": "int",
      "avgBuyPrice": "double",
      "currentPrice": "double",
      "pnl": "double",
      "pnlPercent": "double",
      "allocation": "double — portfolio weight %"
    }
  ],
  "totalInvested": "double",
  "currentValue": "double",
  "totalPnl": "double",
  "totalPnlPercent": "double"
}
```

### OrderResult
```json
{
  "orderId": "string UUID",
  "ticker": "string",
  "quantity": "int",
  "orderType": "MARKET | LIMIT | SL",
  "status": "PLACED | REJECTED | PENDING",
  "executedPrice": "double",
  "timestamp": "ISO-8601 instant",
  "message": "string — status description"
}
```

---

## 5. Error Responses

All services return standard error shapes:

**400 Bad Request** (validation failure):
```json
{
  "timestamp": "2025-03-11T09:15:00.000Z",
  "status": 400,
  "error": "Bad Request",
  "message": "message: must not be blank"
}
```

**403 Forbidden** (MCP — insufficient role):
```json
{
  "error": "access_denied",
  "error_description": "Access is denied — TRADER role required"
}
```

**401 Unauthorized** (MCP — missing/invalid JWT):
```json
{
  "error": "unauthorized",
  "error_description": "Full authentication is required to access this resource"
}
```

**500 Internal Server Error** (ingestion failure):
```json
{
  "status": "error",
  "message": "Failed to read document: Corrupt PDF structure"
}
```

---

## 6. Authentication

### Chat Service (Port 8080)
No authentication required for development. CORS restricted to `localhost:5173` and `localhost:3000`.

### RAG Service (Port 8081)
No authentication required for development. CORS restricted to `localhost:5173`.

### MCP Server (Port 8082)
OAuth2 JWT required for all `/mcp/**` endpoints.

**Getting a development JWT:**
```bash
# If running a local authorization server on port 8090:
curl -X POST http://localhost:8090/oauth2/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials&client_id=fingenius-mcp&client_secret=secret&scope=TRADER"

# Use the returned access_token as Bearer token:
curl -H "Authorization: Bearer <access_token>" http://localhost:8082/mcp/sse
```

**For testing, configure a permissive JWK set:**
```yaml
# application.yml (dev overrides)
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: http://localhost:8090/oauth2/jwks
```

---

*API documentation by Ashish | the100xHuman — FinGenius AI v1.0.0-SNAPSHOT*
