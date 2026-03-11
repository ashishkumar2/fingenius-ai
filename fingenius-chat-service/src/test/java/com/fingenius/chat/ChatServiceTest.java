package com.fingenius.chat;

import com.fingenius.chat.service.FinancialChatService;
import com.fingenius.chat.tool.StockPriceTools;
import com.fingenius.common.dto.StockAnalysis;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for FinancialChatService.
 * Mocks ChatClient to avoid real API calls.
 */
@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ChatClient chatClient;

    @Mock
    private StockPriceTools stockPriceTools;

    // Full integration tests would be in a separate class using Testcontainers

    @Test
    void stockPriceTools_shouldReturnQuoteForHdfcBank() {
        StockPriceTools tools = new StockPriceTools();
        var quote = tools.getStockPrice("HDFCBANK");
        assertThat(quote).isNotNull();
        assertThat(quote.ticker()).isEqualTo("HDFCBANK.NS");
        assertThat(quote.currentPrice()).isGreaterThan(0);
    }

    @Test
    void stockPriceTools_shouldReturnPortfolio() {
        StockPriceTools tools = new StockPriceTools();
        var portfolio = tools.getPortfolio("user-123");
        assertThat(portfolio).isNotNull();
        assertThat(portfolio.holdings()).isNotEmpty();
        assertThat(portfolio.totalPnl()).isNotZero();
    }

    @Test
    void stockPriceTools_shouldReturnMarketMovers() {
        StockPriceTools tools = new StockPriceTools();
        var movers = tools.getMarketMovers();
        assertThat(movers).containsKeys("topGainers", "topLosers", "mostActive");
        assertThat(movers.get("topGainers")).isNotEmpty();
    }
}
