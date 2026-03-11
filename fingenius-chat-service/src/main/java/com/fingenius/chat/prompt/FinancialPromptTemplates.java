package com.fingenius.chat.prompt;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Centralised repository for parameterised financial analysis prompt templates.
 * Uses Spring AI's PromptTemplate with StringTemplate (ST4) syntax.
 */
@Component
public class FinancialPromptTemplates {

    private static final String STOCK_ANALYSIS_TEMPLATE = """
            Analyze the following stock for a {risk_profile} investor:

            Company: {company_name}
            Ticker: {ticker}
            Sector: {sector}
            Current Price: ₹{price}
            PE Ratio: {pe_ratio}
            52-Week Range: ₹{week_low} - ₹{week_high}
            Market Cap: ₹{market_cap} Cr

            Provide a structured analysis covering:
            1. Buy / Hold / Sell rating with confidence level (0-100%)
            2. Key risks (minimum 3)
            3. Growth catalysts (minimum 3)
            4. 12-month price target with rationale
            5. Comparable peer companies

            Respond in JSON format matching the StockAnalysis schema.
            """;

    private static final String PORTFOLIO_REVIEW_TEMPLATE = """
            Review the following investment portfolio for risk and optimization opportunities:

            Investor Profile: {investor_name}
            Risk Tolerance: {risk_tolerance}
            Investment Horizon: {investment_horizon}
            Total Portfolio Value: ₹{total_value}

            Holdings:
            {holdings_table}

            Provide:
            1. Portfolio diversification assessment
            2. Concentration risk analysis
            3. Sector allocation gaps
            4. Rebalancing recommendations
            5. Overall risk score (1-10)
            """;

    private static final String DOCUMENT_QUERY_TEMPLATE = """
            Based on the financial document context provided, answer the following question:

            Question: {question}
            Document Type: {doc_type}
            Company: {company}
            Fiscal Year: {fiscal_year}

            Instructions:
            - Ground your answer strictly in the provided document context
            - Cite specific page numbers or sections when referencing data
            - If the answer is not found in the context, say "This information is not available in the provided document"
            - Format numbers in Indian notation (lakh, crore)
            """;

    private static final String RESEARCH_SUMMARY_TEMPLATE = """
            Generate a comprehensive investment research summary for {company_name}.

            Include:
            1. Business Overview (2-3 sentences)
            2. Financial Highlights (revenue, PAT, margins for last 2 years)
            3. Recent Developments (last quarter)
            4. Management Guidance
            5. Analyst Consensus (if available in context)
            6. Key Risks
            7. Investment Thesis

            Format: Professional equity research note suitable for retail investors.
            Language: {language}
            """;

    public PromptTemplate stockAnalysisTemplate() {
        return new PromptTemplate(STOCK_ANALYSIS_TEMPLATE);
    }

    public PromptTemplate portfolioReviewTemplate() {
        return new PromptTemplate(PORTFOLIO_REVIEW_TEMPLATE);
    }

    public PromptTemplate documentQueryTemplate() {
        return new PromptTemplate(DOCUMENT_QUERY_TEMPLATE);
    }

    public PromptTemplate researchSummaryTemplate() {
        return new PromptTemplate(RESEARCH_SUMMARY_TEMPLATE);
    }

    /**
     * Build a stock analysis prompt for the given parameters.
     */
    public String buildStockAnalysisPrompt(Map<String, Object> params) {
        return stockAnalysisTemplate().render(params);
    }

    /**
     * Build a portfolio review prompt.
     */
    public String buildPortfolioReviewPrompt(Map<String, Object> params) {
        return portfolioReviewTemplate().render(params);
    }
}
