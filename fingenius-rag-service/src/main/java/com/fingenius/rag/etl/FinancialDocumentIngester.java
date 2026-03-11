package com.fingenius.rag.etl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * ETL Pipeline for financial document ingestion.
 *
 * Pipeline stages:
 *   Extract  — TikaDocumentReader reads PDF/Word/HTML documents
 *   Transform — TokenTextSplitter chunks into overlapping windows
 *   Enrich   — Metadata added (company, docType, fiscalYear, source)
 *   Load     — Embedded and stored in PGVector
 */
@Service
public class FinancialDocumentIngester {

    private static final Logger log = LoggerFactory.getLogger(FinancialDocumentIngester.class);

    // Chunk size: 800 tokens, overlap: 200 tokens
    private static final int CHUNK_SIZE    = 800;
    private static final int CHUNK_OVERLAP = 200;
    private static final int MIN_CHUNK     = 5;
    private static final int MAX_CHUNKS    = 10000;

    private final VectorStore vectorStore;

    public FinancialDocumentIngester(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Ingest a single financial document with metadata.
     *
     * @param resource   The PDF/Word/HTML resource to ingest
     * @param company    Company name (e.g. "HDFC Bank")
     * @param docType    Document type (annual_report, rbi_circular, sebi_filing, earnings_call)
     * @param fiscalYear Fiscal year (e.g. "FY24")
     */
    public void ingest(Resource resource, String company, String docType, String fiscalYear) {
        log.info("Starting ingestion: company={}, docType={}, fy={}", company, docType, fiscalYear);

        // EXTRACT: Read document using Apache Tika (supports PDF, DOCX, XLSX, HTML)
        TikaDocumentReader reader = new TikaDocumentReader(resource);
        List<Document> docs = reader.read();
        log.info("Extracted {} raw document(s)", docs.size());

        // TRANSFORM: Split into overlapping token chunks
        TokenTextSplitter splitter = new TokenTextSplitter(
                CHUNK_SIZE, CHUNK_OVERLAP, MIN_CHUNK, MAX_CHUNKS, true);
        List<Document> chunks = splitter.apply(docs);
        log.info("Split into {} chunks", chunks.size());

        // ENRICH: Add domain-specific metadata to every chunk
        chunks.forEach(chunk -> enrichMetadata(chunk, company, docType, fiscalYear,
                resource.getFilename()));

        // LOAD: Embed and store in PGVector
        vectorStore.add(chunks);
        log.info("Successfully loaded {} chunks into vector store for {}", chunks.size(), company);
    }

    /**
     * Batch ingest multiple documents for the same company.
     */
    public void ingestBatch(List<Resource> resources, String company,
                             String docType, String fiscalYear) {
        resources.forEach(r -> ingest(r, company, docType, fiscalYear));
    }

    /**
     * Delete all documents for a specific company and document type.
     */
    public void deleteByCompanyAndDocType(String company, String docType) {
        log.info("Deleting documents: company={}, docType={}", company, docType);
        // PGVector supports metadata filter-based deletion
        vectorStore.delete(List.of());  // Placeholder — implement with filter when API supports it
    }

    private void enrichMetadata(Document doc, String company, String docType,
                                  String fiscalYear, String filename) {
        Map<String, Object> meta = doc.getMetadata();
        meta.put("company",     company);
        meta.put("docType",     docType);
        meta.put("fiscalYear",  fiscalYear);
        meta.put("source",      filename != null ? filename : "unknown");
        meta.put("ingestedAt",  java.time.Instant.now().toString());
    }
}
