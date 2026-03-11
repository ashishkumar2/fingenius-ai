package com.fingenius.eval;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Integration test for the RAG pipeline using Testcontainers.
 *
 * Spins up:
 *   - PGVector (PostgreSQL with vector extension) for document storage
 *   - Ollama for local embedding model (avoids cloud API costs in CI)
 *
 * Disabled by default — enable in CI with @EnabledIfEnvironmentVariable
 * or run manually with: mvn test -pl fingenius-eval-module -Dintegration
 */
@Disabled("Requires Docker — run manually or in CI with Docker-in-Docker")
@SpringBootTest
@Testcontainers
class RagIntegrationTest {

    @Container
    static PostgreSQLContainer<?> pgVector = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg16")
                    .asCompatibleSubstituteFor("postgres"))
            .withDatabaseName("fingenius_test")
            .withUsername("fingenius")
            .withPassword("fingenius");

    @Container
    static GenericContainer<?> ollama = new GenericContainer<>(
            DockerImageName.parse("ollama/ollama:latest"))
            .withExposedPorts(11434);

    @Test
    void shouldIngestAndRetrieveDocument() {
        // 1. Ingest a test document
        // 2. Query via RAG
        // 3. Assert relevancy > threshold
        // Full implementation would autowire RagQueryService and FinancialDocumentIngester
    }

    @Test
    void shouldPassRelevancyEvaluationForHdfcBankQuery() {
        // Test: "What is HDFC Bank's NPA ratio for FY24?" should retrieve
        // relevant context from the ingested HDFC Bank annual report.
    }

    @Test
    void shouldNotHallucinate_WhenDocumentContextIsAbsent() {
        // Test: Query about a company not in the vector store should return
        // "Information not available in provided documents" rather than fabricated data.
    }
}
