package com.fingenius.common.dto;

import java.time.Instant;

/**
 * Real-time stock quote returned by financial tools.
 */
public record StockQuote(
        String ticker,
        String companyName,
        double currentPrice,
        double bid,
        double ask,
        double dayHigh,
        double dayLow,
        double fiftyTwoWeekHigh,
        double fiftyTwoWeekLow,
        double peRatio,
        long volume,
        double marketCap,
        double changePercent,
        Instant timestamp
) {}
