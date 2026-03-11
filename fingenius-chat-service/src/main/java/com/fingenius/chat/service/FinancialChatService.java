package com.fingenius.chat.service;

import com.fingenius.chat.tool.StockPriceTools;
import com.fingenius.common.dto.StockAnalysis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * Core service layer for AI-powered financial interactions.
 *
 * Exposes:
 * - Blocking chat (REST)
 * - Streaming chat (SSE)
 * - Structured stock analysis via .entity()
 * - Multi-stock comparison via ParameterizedTypeReference
 * - Portfolio review
 */
@Service
public class FinancialChatService {

    private static final Logger log = LoggerFactory.getLogger(FinancialChatService.class);

    private final ChatClient chatClient;
    private final StockPriceTools stockPriceTools;

    public FinancialChatService(ChatClient chatClient, StockPriceTools stockPriceTools) {
        this.chatClient = chatClient;
        this.stockPriceTools = stockPriceTools;
    }

    /**
     * Synchronous chat — returns complete AI response.
     * Used for short queries where streaming is not needed.
     */
    public String chat(String message, String sessionId) {
        log.info("Sync chat | session={} | message={}", sessionId, message.substring(0, Math.min(50, message.length())));
        return chatClient.prompt()
                .user(message)
                .advisors(a -> a.param(AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, sessionId))
                .tools(stockPriceTools)
                .call()
                .content();
    }

    /**
     * Streaming chat — delivers tokens progressively via Flux.
     * Used for long responses; consumed by SSE endpoint.
     */
    public Flux<String> chatStream(String message, String sessionId) {
        log.info("Stream chat | session={}", sessionId);
        // Note: tools omitted from streaming — Spring AI M6 + Ollama streaming + tools
        // causes a NullPointerException in MessageAggregator (evalDuration null).
        // Tool calling works in the sync .call() path.
        return chatClient.prompt()
                .user(message)
                .advisors(a -> a.param(AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, sessionId))
                .stream()
                .content();
    }

    /**
     * Structured stock analysis — maps LLM response directly to StockAnalysis record.
     */
    public StockAnalysis analyzeStock(String ticker, String riskProfile) {
        log.info("Structured analysis | ticker={} | riskProfile={}", ticker, riskProfile);
        String prompt = String.format(
                "Analyze %s for a %s investor. Provide a complete structured analysis.", ticker, riskProfile);
        return chatClient.prompt()
                .user(prompt)
                .tools(stockPriceTools)
                .call()
                .entity(StockAnalysis.class);
    }

    /**
     * Multi-stock comparison — returns a list of StockAnalysis objects.
     * Demonstrates ParameterizedTypeReference usage.
     */
    public List<StockAnalysis> compareStocks(List<String> tickers) {
        log.info("Comparing stocks: {}", tickers);
        String prompt = "Compare these stocks and provide individual analysis for each: " +
                String.join(", ", tickers) + ". Return as a JSON array.";
        return chatClient.prompt()
                .user(prompt)
                .tools(stockPriceTools)
                .call()
                .entity(new ParameterizedTypeReference<List<StockAnalysis>>() {});
    }

    /**
     * Portfolio review — uses memory to maintain advisory context.
     */
    public String reviewPortfolio(String userId, String sessionId) {
        log.info("Portfolio review | user={} | session={}", userId, sessionId);
        String prompt = "Review my portfolio for user " + userId +
                ". Analyse concentration risk, diversification, and suggest rebalancing if needed.";
        return chatClient.prompt()
                .user(prompt)
                .advisors(a -> a.param(AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, sessionId))
                .tools(stockPriceTools)
                .call()
                .content();
    }
}
