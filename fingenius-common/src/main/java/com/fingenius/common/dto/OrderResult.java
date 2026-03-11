package com.fingenius.common.dto;

import java.time.Instant;

/**
 * Result of a stock order placement.
 */
public record OrderResult(
        String orderId,
        String ticker,
        int quantity,
        String orderType,   // MARKET, LIMIT, SL
        String status,      // PLACED, PENDING, EXECUTED, FAILED
        double executionPrice,
        Instant timestamp,
        String message
) {}
