-- FinGenius AI Database Initialization
-- Run automatically by Docker on first start

-- Enable PGVector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- Create development database if not exists (main db already created via env var)
CREATE DATABASE fingenius_dev;

-- Spring AI chat memory table
CREATE TABLE IF NOT EXISTS spring_ai_chat_memory (
    conversation_id VARCHAR(255) NOT NULL,
    content         TEXT         NOT NULL,
    type            VARCHAR(50)  NOT NULL,
    "timestamp"     TIMESTAMP    DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_chat_memory_conversation ON spring_ai_chat_memory (conversation_id);

-- Document metadata tracking table
CREATE TABLE IF NOT EXISTS document_metadata (
    id          SERIAL PRIMARY KEY,
    company     VARCHAR(200) NOT NULL,
    doc_type    VARCHAR(100) NOT NULL,
    fiscal_year VARCHAR(20),
    filename    VARCHAR(500),
    chunk_count INT,
    ingested_at TIMESTAMP DEFAULT now()
);

-- PGVector vector store table (auto-created by Spring AI, but shown here for reference)
-- CREATE TABLE IF NOT EXISTS vector_store (
--     id        UUID         DEFAULT gen_random_uuid() PRIMARY KEY,
--     content   TEXT,
--     metadata  JSON,
--     embedding vector(1536)
-- );
-- CREATE INDEX IF NOT EXISTS idx_vector_store_embedding ON vector_store USING hnsw (embedding vector_cosine_ops);
