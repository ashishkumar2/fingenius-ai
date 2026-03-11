package com.fingenius.common.dto;

import java.util.List;

/**
 * User portfolio with holdings and P&L.
 */
public record Portfolio(
        String userId,
        List<Holding> holdings,
        double totalInvested,
        double currentValue,
        double totalPnl,
        double totalPnlPercent
) {
    public record Holding(
            String ticker,
            String companyName,
            int quantity,
            double avgBuyPrice,
            double currentPrice,
            double pnl,
            double pnlPercent,
            double allocation
    ) {}
}
