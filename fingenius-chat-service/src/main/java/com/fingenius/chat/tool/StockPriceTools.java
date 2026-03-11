package com.fingenius.chat.tool;

import com.fingenius.common.dto.OrderResult;
import com.fingenius.common.dto.Portfolio;
import com.fingenius.common.dto.StockQuote;
import com.fingenius.common.util.FinanceUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Declarative tool definitions for Spring AI function calling.
 *
 * The LLM autonomously decides which tools to invoke based on context.
 * Tools are registered with the ChatClient at call-time via .tools(stockPriceTools).
 */
@Component
public class StockPriceTools {

    private static final Logger log = LoggerFactory.getLogger(StockPriceTools.class);

    // Mock data for demo — replace with real market data API (Yahoo Finance, NSE API, etc.)
    private static final Map<String, StockQuote> MOCK_QUOTES = Map.of(
            "HDFCBANK.NS", new StockQuote("HDFCBANK.NS", "HDFC Bank Ltd", 1620.45, 1619.80, 1621.10,
                    1635.00, 1598.20, 1794.00, 1363.55, 18.5, 9_800_000, 1_23_456_78900.0, 1.23, Instant.now()),
            "TCS.NS", new StockQuote("TCS.NS", "Tata Consultancy Services", 3842.10, 3841.50, 3842.75,
                    3860.00, 3810.00, 4255.00, 3056.65, 28.2, 2_500_000, 1_40_234_56700.0, 0.78, Instant.now()),
            "RELIANCE.NS", new StockQuote("RELIANCE.NS", "Reliance Industries Ltd", 2905.30, 2904.50, 2906.10,
                    2930.00, 2880.00, 3217.90, 2220.30, 22.4, 8_100_000, 1_97_000_00000.0, -0.34, Instant.now())
    );

    @Tool(description = "Get the current stock price, bid/ask spread, 52-week range, PE ratio, and market cap for an NSE/BSE listed company")
    public StockQuote getStockPrice(
            @ToolParam(description = "Stock ticker symbol in NSE format, e.g. HDFCBANK.NS, TCS.NS, RELIANCE.NS")
            String ticker) {
        log.info("Tool invoked: getStockPrice({})", ticker);
        String normalised = FinanceUtils.normalizeTicker(ticker);
        StockQuote quote = MOCK_QUOTES.get(normalised.toUpperCase());
        if (quote == null) {
            // Return a placeholder for unknown tickers
            return new StockQuote(normalised, "Unknown Company", 0.0, 0.0, 0.0,
                    0.0, 0.0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, Instant.now());
        }
        return quote;
    }

    @Tool(description = "Get the user's current stock portfolio holdings including quantity, average buy price, current value, and profit/loss")
    public Portfolio getPortfolio(
            @ToolParam(description = "User ID to fetch portfolio for")
            String userId) {
        log.info("Tool invoked: getPortfolio({})", userId);
        // Mock portfolio data
        List<Portfolio.Holding> holdings = List.of(
                new Portfolio.Holding("HDFCBANK.NS", "HDFC Bank", 50, 1450.00, 1620.45, 8522.50, 11.74, 35.2),
                new Portfolio.Holding("TCS.NS", "TCS", 20, 3600.00, 3842.10, 4842.00, 6.72, 33.4),
                new Portfolio.Holding("RELIANCE.NS", "Reliance", 30, 2700.00, 2905.30, 6159.00, 7.60, 31.4)
        );
        double totalInvested = 50 * 1450.00 + 20 * 3600.00 + 30 * 2700.00;
        double currentValue = 50 * 1620.45 + 20 * 3842.10 + 30 * 2905.30;
        double pnl = currentValue - totalInvested;
        return new Portfolio(userId, holdings, totalInvested, currentValue, pnl,
                FinanceUtils.calculatePnlPercent(totalInvested, currentValue));
    }

    @Tool(description = "Place a stock buy or sell order. Order types: MARKET (execute at current price), LIMIT (execute at specified price), SL (stop-loss). Always confirm with user before calling this tool.")
    public OrderResult placeOrder(
            @ToolParam(description = "NSE ticker symbol, e.g. HDFCBANK.NS") String ticker,
            @ToolParam(description = "Number of shares to buy or sell") int quantity,
            @ToolParam(description = "Order type: BUY or SELL") String side,
            @ToolParam(description = "Order type: MARKET, LIMIT, or SL") String orderType) {
        log.info("Tool invoked: placeOrder({}, {}, {}, {})", ticker, quantity, side, orderType);
        // In production, integrate with broker API (Zerodha Kite, Upstox, etc.)
        return new OrderResult(
                UUID.randomUUID().toString(),
                ticker, quantity, orderType,
                "PLACED",
                MOCK_QUOTES.containsKey(ticker.toUpperCase()) ?
                        MOCK_QUOTES.get(ticker.toUpperCase()).currentPrice() : 0.0,
                Instant.now(),
                side + " order placed for " + quantity + " shares of " + ticker
        );
    }

    @Tool(description = "Get the list of top gaining and losing stocks on NSE today")
    public Map<String, List<String>> getMarketMovers() {
        log.info("Tool invoked: getMarketMovers");
        return Map.of(
                "topGainers", List.of("ADANIPORTS.NS +4.2%", "BAJFINANCE.NS +3.1%", "NTPC.NS +2.8%"),
                "topLosers",  List.of("WIPRO.NS -2.1%", "TECHM.NS -1.8%", "COALINDIA.NS -1.5%"),
                "mostActive", List.of("RELIANCE.NS", "HDFCBANK.NS", "TCS.NS")
        );
    }

    @Tool(description = "Search for NSE/BSE listed companies by name or partial ticker symbol")
    public List<Map<String, String>> searchCompany(
            @ToolParam(description = "Company name or partial ticker to search") String query) {
        log.info("Tool invoked: searchCompany({})", query);
        return List.of(
                Map.of("ticker", "HDFCBANK.NS", "name", "HDFC Bank Ltd", "sector", "Banking"),
                Map.of("ticker", "HDFC.NS",     "name", "HDFC Ltd",      "sector", "NBFC"),
                Map.of("ticker", "HDFCLIFE.NS", "name", "HDFC Life Insurance", "sector", "Insurance")
        );
    }
}
