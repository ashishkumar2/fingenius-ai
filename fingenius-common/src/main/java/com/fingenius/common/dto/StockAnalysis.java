package com.fingenius.common.dto;

import java.util.List;

/**
 * Structured output record for stock analysis responses from LLM.
 * Mapped directly via Spring AI's .entity() method.
 */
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
