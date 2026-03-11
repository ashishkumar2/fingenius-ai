package com.fingenius.chat.config;

import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * OpenAI configuration — active on "openai" profile.
 *
 * Provides the OpenAiApi bean and default chat options.
 * Spring AI auto-configuration builds OpenAiChatModel on top of this.
 */
@Configuration
@Profile("openai")
public class OpenAiConfig {

    @Value("${spring.ai.openai.api-key:demo}")
    private String apiKey;

    /**
     * Explicitly creates OpenAiApi with the configured key.
     * Spring AI M6 auto-config picks this up automatically.
     */
    @Bean
    OpenAiApi openAiApi() {
        return new OpenAiApi(apiKey);
    }

    /**
     * Default chat options applied globally — overridable per request.
     */
    @Bean
    OpenAiChatOptions defaultOpenAiChatOptions() {
        return OpenAiChatOptions.builder()
                .model("gpt-4o")
                .temperature(0.3)
                .maxTokens(4096)
                .build();
    }
}
