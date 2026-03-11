package com.fingenius.mcp.tools;

import com.fingenius.common.dto.OrderResult;
import com.fingenius.common.dto.StockQuote;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * MCP Tool definitions exposed via the Spring AI MCP Server.
 *
 * These tools are available to any MCP client (Claude Desktop, external AI agents)
 * that connects to this server. OAuth2 JWT is required for sensitive operations.
 *
 * MCP primitives exposed:
 *   @Tool      — executable functions the LLM can call
 *   @Resource  — static/dynamic data sources (schemas, reference data)
 *   @Prompt    — pre-built prompt templates the LLM can use
 */
@Component
public class FinancialMcpTools {

    private static final Logger log = LoggerFactory.getLogger(FinancialMcpTools.class);

    /**
     * Real-time stock quote — accessible to all authenticated users.
     */
    @Tool(description = "Get real-time stock quote including bid/ask spread, volume, and 52-week range for NSE/BSE listed stocks")
    public StockQuote getQuote(
            @ToolParam(description = "Stock ticker in NSE format, e.g. HDFCBANK.NS") String ticker) {
        log.info("MCP Tool: getQuote({})", ticker);
        // Production: call real market data API
        return new StockQuote(ticker, "Sample Company", 1500.00, 1499.50, 1500.50,
                1520.00, 1480.00, 1800.00, 1200.00, 20.5, 5_000_000, 5_00_000_00000.0, 1.2, Instant.now());
    }

    /**
     * Historical price data for charting and backtesting.
     */
    @Tool(description = "Get historical OHLCV price data for a stock. Period can be 1d, 5d, 1mo, 3mo, 6mo, 1y, 2y, 5y")
    public List<Map<String, Object>> getHistoricalPrices(
            @ToolParam(description = "Stock ticker, e.g. TCS.NS") String ticker,
            @ToolParam(description = "Period: 1d, 5d, 1mo, 3mo, 6mo, 1y, 2y, 5y") String period) {
        log.info("MCP Tool: getHistoricalPrices({}, {})", ticker, period);
        return List.of(
                Map.of("date", "2025-03-01", "open", 3800.0, "high", 3850.0, "low", 3790.0, "close", 3842.10, "volume", 2_500_000),
                Map.of("date", "2025-03-04", "open", 3842.0, "high", 3900.0, "low", 3830.0, "close", 3875.50, "volume", 2_100_000)
        );
    }

    /**
     * NSE sector index performance.
     */
    @Tool(description = "Get NSE sector index performance for today. Available sectors: NIFTY50, NIFTYBANK, NIFTYIT, NIFTYPHARMA, NIFTYAUTO")
    public Map<String, Object> getSectorPerformance(
            @ToolParam(description = "Sector index name, e.g. NIFTYBANK") String sector) {
        log.info("MCP Tool: getSectorPerformance({})", sector);
        return Map.of(
                "sector", sector,
                "value", 52340.50,
                "changePercent", 0.85,
                "topGainer", "HDFCBANK.NS",
                "topLoser", "BANKBARODA.NS"
        );
    }

    /**
     * Order placement — requires TRADER role (OAuth2 JWT scope).
     */
    @Tool(description = "Place a stock order on behalf of an authenticated trader. Requires TRADER role. " +
                         "Always confirm order details with the user before calling this tool.")
    @PreAuthorize("hasRole('TRADER')")
    public OrderResult placeOrder(
            @ToolParam(description = "Stock ticker, e.g. HDFCBANK.NS") String ticker,
            @ToolParam(description = "Number of shares") int quantity,
            @ToolParam(description = "BUY or SELL") String side,
            @ToolParam(description = "MARKET, LIMIT, or SL") String orderType,
            @ToolParam(description = "Limit price (required for LIMIT and SL orders, 0 for MARKET)") double limitPrice) {
        log.info("MCP Tool: placeOrder({}, {}, {}, {})", ticker, quantity, side, orderType);
        return new OrderResult(UUID.randomUUID().toString(), ticker, quantity, orderType,
                "PLACED", limitPrice > 0 ? limitPrice : 0.0, Instant.now(),
                side + " order placed successfully");
    }

    /**
     * Fundamental financial ratios.
     */
    @Tool(description = "Get key financial ratios for a listed company: PE, PB, ROE, ROCE, D/E, current ratio")
    public Map<String, Object> getFinancialRatios(
            @ToolParam(description = "Stock ticker, e.g. INFY.NS") String ticker) {
        log.info("MCP Tool: getFinancialRatios({})", ticker);
        return Map.of(
                "ticker",    ticker,
                "pe",        28.5,
                "pb",        7.2,
                "roe",       31.4,
                "roce",      42.8,
                "debtEquity", 0.03,
                "currentRatio", 3.2,
                "dividendYield", 2.8
        );
    }
}
