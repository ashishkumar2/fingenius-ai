package com.fingenius.rag.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.chat.client.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

/**
 * RAG query service offering two retrieval modes:
 *
 * 1. Simple RAG — QuestionAnswerAdvisor (fast, straightforward)
 * 2. Modular RAG — RetrievalAugmentationAdvisor with query rewriting (production-grade)
 */
@Service
public class RagQueryService {

    private static final Logger log = LoggerFactory.getLogger(RagQueryService.class);

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final ChatModel chatModel;

    public RagQueryService(ChatClient financialChatClient, VectorStore vectorStore, ChatModel chatModel) {
        this.chatClient = financialChatClient;
        this.vectorStore = vectorStore;
        this.chatModel = chatModel;
    }

    /**
     * Simple RAG query — filters by company name.
     * Uses QuestionAnswerAdvisor with a similarity threshold.
     */
    public String queryDocument(String question, String company) {
        log.info("Simple RAG query | company={} | question={}", company, question);

        var filterExpression = new FilterExpressionBuilder()
                .eq("company", company)
                .build();

        var qaAdvisor = QuestionAnswerAdvisor.builder(vectorStore)
                .searchRequest(SearchRequest.builder()
                        .similarityThreshold(0.7)
                        .topK(5)
                        .filterExpression(filterExpression)
                        .build())
                .build();

        return chatClient.prompt()
                .user(question)
                .advisors(qaAdvisor)
                .call()
                .content();
    }

    /**
     * Modular RAG query — uses RetrievalAugmentationAdvisor with query rewriting.
     * Rewrites the user's question to improve retrieval precision before embedding.
     */
    public String queryDocumentModular(String question, String company, String docType) {
        log.info("Modular RAG query | company={} | docType={} | question={}", company, docType, question);

        var filterExpression = new FilterExpressionBuilder()
                .and(
                    new FilterExpressionBuilder().eq("company", company),
                    new FilterExpressionBuilder().eq("docType", docType)
                )
                .build();

        var ragAdvisor = RetrievalAugmentationAdvisor.builder()
                .queryTransformers(
                        RewriteQueryTransformer.builder()
                                .chatClientBuilder(ChatClient.builder(chatModel))
                                .build()
                )
                .documentRetriever(
                        VectorStoreDocumentRetriever.builder()
                                .similarityThreshold(0.50)
                                .topK(8)
                                .vectorStore(vectorStore)
                                .filterExpression(filterExpression)
                                .build()
                )
                .build();

        return chatClient.prompt()
                .user(question)
                .advisors(ragAdvisor)
                .call()
                .content();
    }

    /**
     * Cross-company comparison — retrieves from multiple companies simultaneously.
     */
    public String compareAcrossCompanies(String question, java.util.List<String> companies) {
        log.info("Cross-company RAG query | companies={}", companies);

        String companyList = String.join(", ", companies);
        String augmentedQuestion = String.format(
                "Compare the following companies: %s. %s", companyList, question);

        var qaAdvisor = QuestionAnswerAdvisor.builder(vectorStore)
                .searchRequest(SearchRequest.builder()
                        .similarityThreshold(0.65)
                        .topK(10)
                        .build())
                .build();

        return chatClient.prompt()
                .user(augmentedQuestion)
                .advisors(qaAdvisor)
                .call()
                .content();
    }
}
