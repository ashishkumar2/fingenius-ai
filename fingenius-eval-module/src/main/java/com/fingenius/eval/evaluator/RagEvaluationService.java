package com.fingenius.eval.evaluator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.ai.evaluation.RelevancyEvaluator;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Evaluation service for measuring RAG pipeline quality.
 *
 * Uses Spring AI's built-in evaluators:
 * - RelevancyEvaluator: checks if retrieved context is relevant to the question
 * - FactCheckEvaluator (custom): cross-references answer against source documents
 *
 * Run these evaluations periodically or as part of CI/CD to guard against
 * regression in retrieval quality.
 */
@Service
public class RagEvaluationService {

    private static final Logger log = LoggerFactory.getLogger(RagEvaluationService.class);

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final ChatModel chatModel;

    public RagEvaluationService(ChatClient financialChatClient, VectorStore vectorStore, ChatModel chatModel) {
        this.chatClient = financialChatClient;
        this.vectorStore = vectorStore;
        this.chatModel = chatModel;
    }

    /**
     * Evaluate relevancy — are the retrieved documents relevant to the question?
     */
    public EvaluationResult evaluateRelevancy(String question, String answer,
                                               List<org.springframework.ai.document.Document> retrievedDocs) {
        log.info("Evaluating relevancy for question: {}", question.substring(0, Math.min(60, question.length())));

        RelevancyEvaluator evaluator = new RelevancyEvaluator(ChatClient.builder(chatModel));

        EvaluationRequest request = new EvaluationRequest(question, retrievedDocs, answer);
        EvaluationResponse response = evaluator.evaluate(request);

        log.info("Relevancy evaluation: pass={}, score={}", response.isPass(), response.getScore());
        return new EvaluationResult(
                "relevancy",
                response.isPass(),
                response.getScore(),
                response.getFeedback(),
                question
        );
    }

    /**
     * Evaluate faithfulness — is the answer grounded in the retrieved context?
     * A custom evaluation that asks the LLM to verify each claim.
     */
    public EvaluationResult evaluateFaithfulness(String question, String answer,
                                                   List<org.springframework.ai.document.Document> context) {
        log.info("Evaluating faithfulness...");

        String contextText = context.stream()
                .map(org.springframework.ai.document.Document::getText)
                .reduce("", (a, b) -> a + "\n---\n" + b);

        String evalPrompt = String.format("""
                You are an evaluation judge. Given a question, an answer, and source context,
                determine if every claim in the answer is supported by the context.

                Question: %s

                Answer: %s

                Context:
                %s

                Respond with JSON: {"faithful": true/false, "score": 0.0-1.0, "unsupported_claims": [...]}
                """, question, answer, contextText);

        String evalResult = chatClient.prompt()
                .user(evalPrompt)
                .call()
                .content();

        // Parse result — in production use proper JSON parsing
        boolean faithful = evalResult != null && evalResult.contains("\"faithful\": true");
        double score = faithful ? 1.0 : 0.5;

        return new EvaluationResult("faithfulness", faithful, score, evalResult, question);
    }

    /**
     * Run a complete evaluation suite on a set of Q&A pairs.
     */
    public List<EvaluationResult> runBenchmark(List<QaPair> testCases) {
        log.info("Running evaluation benchmark on {} test cases", testCases.size());
        return testCases.stream()
                .map(tc -> {
                    try {
                        // Retrieve documents and generate answer
                        var docs = vectorStore.similaritySearch(tc.question());
                        String answer = chatClient.prompt()
                                .user(tc.question())
                                .call()
                                .content();
                        return evaluateRelevancy(tc.question(), answer, docs);
                    } catch (Exception e) {
                        log.error("Eval failed for: {}", tc.question(), e);
                        return new EvaluationResult("error", false, 0.0, e.getMessage(), tc.question());
                    }
                })
                .toList();
    }

    /**
     * Immutable result of a single evaluation run.
     */
    public record EvaluationResult(
            String evaluationType,
            boolean passed,
            double score,
            String feedback,
            String question
    ) {}

    /**
     * A question-answer pair for benchmarking.
     */
    public record QaPair(
            String question,
            String expectedAnswer,   // Optional — used for exact-match evaluation
            String company,
            String docType
    ) {}
}
