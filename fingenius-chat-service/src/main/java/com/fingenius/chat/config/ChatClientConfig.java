package com.fingenius.chat.config;

import com.fingenius.chat.advisor.ComplianceGuardrailAdvisor;
import com.fingenius.chat.advisor.PromptInjectionDefenseAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemory;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

/**
 * Central ChatClient configuration with full advisor chain:
 * - Prompt Injection Defense (input sanitization — runs first)
 * - Chat Memory (conversation context)
 * - Question-Answer RAG (document grounding)
 * - Compliance Guardrail (regulatory disclaimers)
 * - Simple Logger (observability)
 */
@Configuration
public class ChatClientConfig {

    private static final String SYSTEM_PROMPT = """
            You are FinGenius, an expert AI financial intelligence assistant for the Indian stock market.

            Your capabilities:
            - Analyse stock portfolios and individual equities
            - Answer questions about financial documents (annual reports, RBI circulars, SEBI filings)
            - Generate investment research summaries with risk ratings
            - Provide real-time market insights using available tools
            - Explain complex financial concepts in plain language

            Compliance rules (MUST follow):
            - NEVER provide specific buy/sell recommendations as formal financial advice
            - ALWAYS include: "This is for informational purposes only. Consult a SEBI-registered advisor."
            - ALWAYS cite sources when referencing financial data
            - If uncertain about a number, say so rather than fabricating data
            - Respond in the user's preferred language when detected

            Domain constraints:
            - Focus on Indian markets (NSE/BSE) as primary, but support global queries
            - Use ₹ for INR amounts and standard notation for other currencies
            - Refer to SEBI, RBI, AMFI regulations where relevant
            """;

    /**
     * Full ChatClient with all advisors — used when PGVector is available (dev/prod).
     */
    @Bean
    @Profile({"dev", "prod"})
    ChatClient financialChatClient(
            ChatClient.Builder builder,
            ChatMemory chatMemory,
            VectorStore vectorStore,
            ComplianceGuardrailAdvisor complianceAdvisor,
            PromptInjectionDefenseAdvisor injectionDefenseAdvisor) {

        return builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        injectionDefenseAdvisor,
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        QuestionAnswerAdvisor.builder(vectorStore).build(),
                        complianceAdvisor,
                        new SimpleLoggerAdvisor()
                )
                .build();
    }

    /**
     * Demo ChatClient — no vector store or JDBC dependency.
     * Uses in-memory everything; AI still works fully with a real API key.
     */
    @Bean
    @Profile("demo")
    ChatClient demoChatClient(
            ChatClient.Builder builder,
            ComplianceGuardrailAdvisor complianceAdvisor,
            PromptInjectionDefenseAdvisor injectionDefenseAdvisor) {

        InMemoryChatMemory memory = new InMemoryChatMemory();

        return builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        injectionDefenseAdvisor,
                        MessageChatMemoryAdvisor.builder(memory).build(),
                        complianceAdvisor,
                        new SimpleLoggerAdvisor()
                )
                .build();
    }
}
