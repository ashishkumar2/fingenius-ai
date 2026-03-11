package com.fingenius.rag.controller;

import com.fingenius.rag.etl.FinancialDocumentIngester;
import com.fingenius.rag.service.RagQueryService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * REST controller for document ingestion and RAG queries.
 *
 * Endpoints:
 *   POST /api/rag/ingest               — upload and ingest a financial document
 *   GET  /api/rag/query                — simple RAG query
 *   GET  /api/rag/query/advanced       — modular RAG with query rewriting
 *   GET  /api/rag/compare              — cross-company comparison
 */
@RestController
@RequestMapping("/api/rag")
@CrossOrigin(origins = "${fingenius.cors.allowed-origins:http://localhost:5173}")
public class RagController {

    private final FinancialDocumentIngester ingester;
    private final RagQueryService ragQueryService;

    public RagController(FinancialDocumentIngester ingester, RagQueryService ragQueryService) {
        this.ingester = ingester;
        this.ragQueryService = ragQueryService;
    }

    /**
     * Upload and ingest a financial document.
     * Supports PDF, DOCX, XLSX, HTML formats via Apache Tika.
     */
    @PostMapping("/ingest")
    public ResponseEntity<Map<String, String>> ingestDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("company") String company,
            @RequestParam("docType") String docType,
            @RequestParam(value = "fiscalYear", defaultValue = "FY25") String fiscalYear) {

        try {
            Resource resource = file.getResource();
            ingester.ingest(resource, company, docType, fiscalYear);
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "Document ingested successfully",
                    "company", company,
                    "docType", docType,
                    "filename", file.getOriginalFilename()
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "status", "error",
                    "message", e.getMessage()
            ));
        }
    }

    /**
     * Simple RAG query filtered by company.
     */
    @GetMapping("/query")
    public ResponseEntity<Map<String, String>> query(
            @RequestParam String question,
            @RequestParam String company) {
        String answer = ragQueryService.queryDocument(question, company);
        return ResponseEntity.ok(Map.of("answer", answer, "company", company));
    }

    /**
     * Advanced modular RAG query with query rewriting.
     */
    @GetMapping("/query/advanced")
    public ResponseEntity<Map<String, String>> queryAdvanced(
            @RequestParam String question,
            @RequestParam String company,
            @RequestParam(defaultValue = "annual_report") String docType) {
        String answer = ragQueryService.queryDocumentModular(question, company, docType);
        return ResponseEntity.ok(Map.of(
                "answer", answer,
                "company", company,
                "docType", docType,
                "mode", "modular-rag-with-query-rewriting"
        ));
    }

    /**
     * Cross-company comparison using RAG.
     */
    @GetMapping("/compare")
    public ResponseEntity<Map<String, String>> compare(
            @RequestParam String question,
            @RequestParam List<String> companies) {
        String answer = ragQueryService.compareAcrossCompanies(question, companies);
        return ResponseEntity.ok(Map.of("answer", answer));
    }
}
