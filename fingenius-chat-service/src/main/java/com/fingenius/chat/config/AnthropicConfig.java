package com.fingenius.chat.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.api.AnthropicApi;

/**
 * Anthropic Claude configuration — active on "anthropic" profile.
 *
 * Provides AnthropicApi bean; Spring AI auto-config builds AnthropicChatModel on top.
 */
@Configuration
@Profile("anthropic")
public class AnthropicConfig {

    @Value("${spring.ai.anthropic.api-key:demo}")
    private String apiKey;

    @Bean
    AnthropicApi anthropicApi() {
        return new AnthropicApi(apiKey);
    }

    @Bean
    AnthropicChatOptions defaultAnthropicChatOptions() {
        return AnthropicChatOptions.builder()
                .model("claude-opus-4-6")
                .temperature(0.3)
                .maxTokens(8192)
                .build();
    }
}
