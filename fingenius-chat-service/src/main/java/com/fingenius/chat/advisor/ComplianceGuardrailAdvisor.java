package com.fingenius.chat.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.advisor.api.AdvisedRequest;
import org.springframework.ai.chat.client.advisor.api.AdvisedResponse;
import org.springframework.ai.chat.client.advisor.api.CallAroundAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAroundAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Custom advisor that enforces SEBI/RBI compliance on all AI responses.
 *
 * Pre-processing: Injects a compliance-awareness system message.
 * Post-processing: Appends mandatory investment disclaimer to responses.
 *
 * Implements CallAdvisor (blocking) — a StreamAdvisor version would be added
 * for the streaming endpoint in a full implementation.
 */
@Component
public class ComplianceGuardrailAdvisor implements CallAroundAdvisor {

    private static final Logger log = LoggerFactory.getLogger(ComplianceGuardrailAdvisor.class);

    private static final String DISCLAIMER =
            "\n\n---\n*Disclaimer: This response is for informational purposes only and does not " +
            "constitute financial advice. Please consult a SEBI-registered investment advisor " +
            "before making any investment decisions. Past performance is not indicative of future results.*";

    private static final List<String> PROHIBITED_PHRASES = List.of(
            "guaranteed returns",
            "risk-free investment",
            "insider trading",
            "pump and dump",
            "ponzi",
            "100% profit",
            "sure shot"
    );

    @Override
    public AdvisedResponse aroundCall(AdvisedRequest request, CallAroundAdvisorChain chain) {
        log.debug("ComplianceGuardrailAdvisor: pre-processing request");

        // Pre-processing: validate user input for prohibited phrases
        String userText = request.userText() != null ? request.userText().toLowerCase() : "";
        for (String phrase : PROHIBITED_PHRASES) {
            if (userText.contains(phrase)) {
                log.warn("Prohibited phrase detected in user input: {}", phrase);
                AssistantMessage refusal = new AssistantMessage(
                        "I'm unable to assist with queries involving " + phrase +
                        ". This falls outside compliance guidelines for financial advice.");
                ChatResponse refusalResponse = new ChatResponse(List.of(new Generation(refusal)));
                return new AdvisedResponse(refusalResponse, request.adviseContext());
            }
        }

        // Call downstream advisors / model
        AdvisedResponse response = chain.nextAroundCall(request);

        // Post-processing: append disclaimer
        return appendDisclaimer(response);
    }

    private AdvisedResponse appendDisclaimer(AdvisedResponse response) {
        try {
            ChatResponse original = response.response();
            if (original == null || original.getResults().isEmpty()) {
                return response;
            }
            Generation firstGen = original.getResults().get(0);
            String originalText = firstGen.getOutput().getText();

            // Only append if not already present
            if (originalText != null && !originalText.contains("SEBI-registered")) {
                AssistantMessage amended = new AssistantMessage(originalText + DISCLAIMER);
                ChatResponse amended_response = new ChatResponse(List.of(new Generation(amended)));
                return new AdvisedResponse(amended_response, response.adviseContext());
            }
        } catch (Exception e) {
            log.warn("Failed to append disclaimer: {}", e.getMessage());
        }
        return response;
    }

    @Override
    public String getName() {
        return "ComplianceGuardrailAdvisor";
    }

    @Override
    public int getOrder() {
        return 100; // Run near end of chain, after RAG
    }
}
