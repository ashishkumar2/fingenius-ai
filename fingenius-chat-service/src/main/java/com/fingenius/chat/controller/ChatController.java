package com.fingenius.chat.controller;

import com.fingenius.chat.service.FinancialChatService;
import com.fingenius.common.dto.ChatRequest;
import com.fingenius.common.dto.StockAnalysis;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST + SSE controller for FinGenius chat endpoints.
 *
 * Endpoints:
 *   POST /api/chat          — synchronous chat
 *   POST /api/chat/stream   — SSE streaming chat
 *   GET  /api/stocks/{ticker}/analyze     — structured stock analysis
 *   GET  /api/stocks/compare              — multi-stock comparison
 *   GET  /api/portfolio/{userId}/review   — portfolio review
 */
@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "${fingenius.cors.allowed-origins:http://localhost:5173}")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final FinancialChatService chatService;

    public ChatController(FinancialChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * Synchronous chat endpoint — returns complete response as JSON.
     */
    @PostMapping("/chat")
    public ResponseEntity<Map<String, String>> chat(@Valid @RequestBody ChatRequest request) {
        String sessionId = resolveSessionId(request.sessionId());
        try {
            String response = chatService.chat(request.message(), sessionId);
            return ResponseEntity.ok(Map.of("response", response, "sessionId", sessionId));
        } catch (NonTransientAiException e) {
            log.error("AI provider error: {}", e.getMessage());
            String msg = e.getMessage() != null && e.getMessage().contains("429")
                ? "AI provider rate limit reached. Please wait a moment and try again."
                : "AI provider error: " + e.getMessage();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", msg, "sessionId", sessionId));
        } catch (Exception e) {
            log.error("Chat error", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Unexpected error: " + e.getMessage(), "sessionId", sessionId));
        }
    }

    /**
     * Server-Sent Events streaming endpoint — delivers tokens progressively.
     * Frontend consumes via EventSource API.
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@Valid @RequestBody ChatRequest request) {
        String sessionId = resolveSessionId(request.sessionId());
        return chatService.chatStream(request.message(), sessionId);
    }

    /**
     * Structured stock analysis — returns strongly typed StockAnalysis JSON.
     */
    @GetMapping("/stocks/{ticker}/analyze")
    public ResponseEntity<StockAnalysis> analyzeStock(
            @PathVariable String ticker,
            @RequestParam(defaultValue = "moderate") String riskProfile) {
        StockAnalysis analysis = chatService.analyzeStock(ticker, riskProfile);
        return ResponseEntity.ok(analysis);
    }

    /**
     * Compare multiple stocks — returns a list of analyses.
     */
    @GetMapping("/stocks/compare")
    public ResponseEntity<List<StockAnalysis>> compareStocks(
            @RequestParam List<String> tickers) {
        List<StockAnalysis> comparison = chatService.compareStocks(tickers);
        return ResponseEntity.ok(comparison);
    }

    /**
     * Portfolio review endpoint.
     */
    @GetMapping("/portfolio/{userId}/review")
    public ResponseEntity<Map<String, String>> reviewPortfolio(
            @PathVariable String userId,
            @RequestParam(required = false) String sessionId) {
        String sid = resolveSessionId(sessionId);
        String review = chatService.reviewPortfolio(userId, sid);
        return ResponseEntity.ok(Map.of("review", review, "sessionId", sid));
    }

    private String resolveSessionId(String provided) {
        return (provided != null && !provided.isBlank()) ? provided : UUID.randomUUID().toString();
    }
}
