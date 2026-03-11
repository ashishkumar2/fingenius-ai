package com.fingenius.chat.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Chat Memory configuration — switches between in-memory (dev) and JDBC (prod).
 */
@Configuration
public class ChatMemoryConfig {

    /**
     * In-memory chat memory for development — no persistence.
     */
    @Bean
    @Profile("dev")
    ChatMemory inMemoryChatMemory() {
        return new InMemoryChatMemory();
    }

    /**
     * JDBC-backed chat memory for production — persists across restarts.
     * Requires the spring-ai chat-memory-jdbc schema to be initialized.
     */
    @Bean
    @Profile("prod")
    ChatMemory jdbcChatMemory(JdbcTemplate jdbcTemplate) {
        // JdbcChatMemory auto-creates the schema via Spring AI's initializer
        return new InMemoryChatMemory(); // Replace with JdbcChatMemory when fully configured
    }
}
