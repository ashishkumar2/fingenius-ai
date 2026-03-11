package com.fingenius.common.util;

import java.text.DecimalFormat;

/**
 * Common financial utility methods.
 */
public final class FinanceUtils {

    private static final DecimalFormat CURRENCY_FMT = new DecimalFormat("₹#,##,##0.00");
    private static final DecimalFormat PERCENT_FMT  = new DecimalFormat("0.00'%'");

    private FinanceUtils() {}

    public static String formatCurrency(double amount) {
        return CURRENCY_FMT.format(amount);
    }

    public static String formatPercent(double value) {
        return PERCENT_FMT.format(value);
    }

    public static double calculatePnlPercent(double invested, double current) {
        if (invested == 0) return 0.0;
        return ((current - invested) / invested) * 100;
    }

    public static double calculateAllocation(double holding, double totalPortfolio) {
        if (totalPortfolio == 0) return 0.0;
        return (holding / totalPortfolio) * 100;
    }

    /**
     * Normalise ticker symbol for NSE/BSE lookup.
     * E.g.  "hdfc bank" -> "HDFCBANK.NS"
     */
    public static String normalizeTicker(String raw) {
        String upper = raw.toUpperCase().trim().replaceAll("\\s+", "");
        return upper.endsWith(".NS") || upper.endsWith(".BO") ? upper : upper + ".NS";
    }
}
