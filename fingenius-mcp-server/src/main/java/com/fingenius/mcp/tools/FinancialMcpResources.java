package com.fingenius.mcp.tools;

import org.springframework.stereotype.Component;

/**
 * MCP Resources — static and dynamic data sources exposed to MCP clients.
 *
 * Resources provide structured reference data (schemas, lists, definitions)
 * that LLMs can read to ground their responses without function execution.
 *
 * In Spring AI 1.1, resources are annotated with @McpResource.
 * This class demonstrates the resource pattern using comments and doc methods.
 */
@Component
public class FinancialMcpResources {

    /**
     * Resource: NSE-listed company database schema.
     * URI: fin://schema/nse-listed
     *
     * Provides the LLM with knowledge of available data structures
     * so it can generate accurate SQL/filter queries.
     */
    public String getNseSchema() {
        return """
                {
                  "table": "nse_companies",
                  "columns": [
                    {"name": "ticker",       "type": "VARCHAR(20)",  "description": "NSE ticker symbol, e.g. HDFCBANK"},
                    {"name": "company_name", "type": "VARCHAR(200)", "description": "Full legal company name"},
                    {"name": "sector",       "type": "VARCHAR(100)", "description": "NSE sector classification"},
                    {"name": "industry",     "type": "VARCHAR(100)", "description": "Industry sub-category"},
                    {"name": "market_cap",   "type": "BIGINT",       "description": "Market capitalisation in INR crores"},
                    {"name": "pe_ratio",     "type": "DECIMAL(10,2)","description": "Price-to-earnings ratio (TTM)"},
                    {"name": "listed_date",  "type": "DATE",         "description": "IPO / listing date on NSE"},
                    {"name": "isin",         "type": "CHAR(12)",     "description": "International Securities Identification Number"}
                  ],
                  "sampleQuery": "SELECT ticker, company_name, pe_ratio FROM nse_companies WHERE sector = 'Banking' ORDER BY market_cap DESC LIMIT 10"
                }
                """;
    }

    /**
     * Resource: SEBI regulatory framework reference.
     * URI: fin://regulations/sebi-categories
     */
    public String getSebiRegulationCategories() {
        return """
                SEBI Regulatory Categories for Mutual Funds (SEBI Circular Oct 2017):

                Equity Schemes:
                  - Multi Cap Fund: ≥75% equity across large/mid/small cap
                  - Large Cap Fund: ≥80% in top 100 stocks by market cap
                  - Mid Cap Fund: ≥65% in 101-250 ranked stocks
                  - Small Cap Fund: ≥65% in 251+ ranked stocks
                  - ELSS: ≥80% equity, 3-year lock-in, tax benefit u/s 80C

                Debt Schemes:
                  - Liquid Fund: Maturity ≤91 days
                  - Ultra Short Duration: 3-6 months Macaulay duration
                  - Short Duration: 1-3 years
                  - Medium Duration: 3-4 years
                  - Long Duration: >7 years

                Hybrid Schemes:
                  - Aggressive Hybrid: 65-80% equity, 20-35% debt
                  - Conservative Hybrid: 10-25% equity, 75-90% debt
                  - Balanced Advantage: Dynamic equity allocation
                """;
    }

    /**
     * Resource: Common financial abbreviations used in Indian markets.
     * URI: fin://reference/abbreviations
     */
    public String getFinancialAbbreviations() {
        return """
                Common Indian Financial Market Abbreviations:

                Market Indices:
                  NIFTY50   — National Stock Exchange's benchmark index (50 stocks)
                  SENSEX    — BSE Sensitive Index (30 stocks)
                  NIFTYBANK — Banking sector index

                Regulatory Bodies:
                  SEBI   — Securities and Exchange Board of India
                  RBI    — Reserve Bank of India
                  AMFI   — Association of Mutual Funds in India
                  IRDAI  — Insurance Regulatory and Development Authority

                Financial Metrics:
                  NPA    — Non-Performing Assets (bad loans)
                  GNPA   — Gross Non-Performing Assets
                  NNPA   — Net Non-Performing Assets
                  PAT    — Profit After Tax
                  EBITDA — Earnings Before Interest, Tax, Depreciation, Amortisation
                  EPS    — Earnings Per Share
                  NAV    — Net Asset Value (mutual funds)
                  AUM    — Assets Under Management
                """;
    }
}
