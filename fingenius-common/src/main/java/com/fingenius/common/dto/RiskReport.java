package com.fingenius.common.dto;

import java.util.List;

/**
 * Structured risk assessment report.
 */
public record RiskReport(
        String portfolioId,
        String riskLevel,           // LOW, MODERATE, HIGH, VERY_HIGH
        double volatilityScore,
        double concentrationRisk,
        double liquidityRisk,
        List<String> topRisks,
        List<String> mitigationStrategies,
        double sharpeRatio,
        double maxDrawdown,
        String recommendation
) {}
