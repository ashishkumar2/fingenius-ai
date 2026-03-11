package com.fingenius.chat.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.advisor.api.AdvisedRequest;
import org.springframework.ai.chat.client.advisor.api.AdvisedResponse;
import org.springframework.ai.chat.client.advisor.api.CallAroundAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAroundAdvisorChain;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Advisor that sanitizes user input to prevent prompt injection attacks.
 *
 * Detects and neutralizes common injection patterns such as:
 * - "Ignore previous instructions..."
 * - "You are now..." / "Pretend you are..."
 * - System prompt override attempts
 */
@Component
public class PromptInjectionDefenseAdvisor implements CallAroundAdvisor {

    private static final Logger log = LoggerFactory.getLogger(PromptInjectionDefenseAdvisor.class);

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("ignore (all )?(previous|prior|above) instructions?", Pattern.CASE_INSENSITIVE),
            Pattern.compile("you are now", Pattern.CASE_INSENSITIVE),
            Pattern.compile("pretend (you are|to be)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("disregard (your|all) (previous )?instructions?", Pattern.CASE_INSENSITIVE),
            Pattern.compile("system prompt", Pattern.CASE_INSENSITIVE),
            Pattern.compile("new persona", Pattern.CASE_INSENSITIVE),
            Pattern.compile("jailbreak", Pattern.CASE_INSENSITIVE),
            Pattern.compile("DAN mode", Pattern.CASE_INSENSITIVE)
    );

    @Override
    public AdvisedResponse aroundCall(AdvisedRequest request, CallAroundAdvisorChain chain) {
        String sanitized = sanitize(request.userText());
        if (!sanitized.equals(request.userText())) {
            log.warn("Potential prompt injection detected and sanitized");
            request = AdvisedRequest.from(request).userText(sanitized).build();
        }
        return chain.nextAroundCall(request);
    }

    private String sanitize(String input) {
        if (input == null) return null;
        String result = input;
        for (Pattern pattern : INJECTION_PATTERNS) {
            result = pattern.matcher(result).replaceAll("[removed]");
        }
        return result;
    }

    @Override
    public String getName() {
        return "PromptInjectionDefenseAdvisor";
    }

    @Override
    public int getOrder() {
        return -100; // Run first — before any other advisor
    }
}
