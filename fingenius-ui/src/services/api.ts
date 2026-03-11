import axios from 'axios'
import type { StockAnalysis, DocumentUpload } from '../types'

const chatApi = axios.create({ baseURL: '/api' })
const ragApi  = axios.create({ baseURL: '/api/rag' })

// ────────────────────────────────────────────────────────
// Chat endpoints
// ────────────────────────────────────────────────────────

export const sendChat = async (
  message: string,
  sessionId: string,
  userId?: string,
): Promise<{ response: string; sessionId: string }> => {
  const { data } = await chatApi.post('/chat', { message, sessionId, userId, streaming: false })
  return data
}

/**
 * Create an EventSource for SSE streaming.
 * The backend produces text/event-stream tokens.
 */
export const createChatStream = (
  message: string,
  sessionId: string,
  onToken: (token: string) => void,
  onDone: () => void,
  onError: (err: Error) => void,
) => {
  // POST body sent via fetch — EventSource only supports GET natively
  const controller = new AbortController()

  fetch('/api/chat/stream', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
    body: JSON.stringify({ message, sessionId, streaming: true }),
    signal: controller.signal,
  })
    .then(async (res) => {
      if (!res.body) { onError(new Error('No response body')); return }
      const reader = res.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      while (true) {
        const { done, value } = await reader.read()
        if (done) { onDone(); break }
        // Accumulate chunks and parse SSE lines: "data: token\n\n"
        buffer += decoder.decode(value, { stream: true })
        const lines = buffer.split('\n')
        buffer = lines.pop() ?? ''   // keep incomplete last line in buffer
        for (const line of lines) {
          if (line.startsWith('data:')) {
            const token = line.slice(5)  // strip "data:" prefix
            if (token) onToken(token)
          }
        }
      }
    })
    .catch((err) => { if (err.name !== 'AbortError') onError(err) })

  return () => controller.abort()
}

// ────────────────────────────────────────────────────────
// Stock analysis endpoints
// ────────────────────────────────────────────────────────

export const analyzeStock = async (
  ticker: string,
  riskProfile = 'moderate',
): Promise<StockAnalysis> => {
  const { data } = await chatApi.get(`/stocks/${ticker}/analyze`, { params: { riskProfile } })
  return data
}

export const compareStocks = async (tickers: string[]): Promise<StockAnalysis[]> => {
  const { data } = await chatApi.get('/stocks/compare', { params: { tickers: tickers.join(',') } })
  return data
}

// ────────────────────────────────────────────────────────
// Portfolio endpoints
// ────────────────────────────────────────────────────────

export const getPortfolioReview = async (
  userId: string,
  sessionId?: string,
): Promise<{ review: string; sessionId: string }> => {
  const { data } = await chatApi.get(`/portfolio/${userId}/review`, { params: { sessionId } })
  return data
}

// ────────────────────────────────────────────────────────
// RAG / Document endpoints
// ────────────────────────────────────────────────────────

export const ingestDocument = async (upload: DocumentUpload): Promise<{ status: string; message: string }> => {
  const form = new FormData()
  form.append('file', upload.file)
  form.append('company', upload.company)
  form.append('docType', upload.docType)
  form.append('fiscalYear', upload.fiscalYear)
  const { data } = await ragApi.post('/ingest', form, { headers: { 'Content-Type': 'multipart/form-data' } })
  return data
}

export const queryDocument = async (
  question: string,
  company: string,
): Promise<{ answer: string; company: string }> => {
  const { data } = await ragApi.get('/query', { params: { question, company } })
  return data
}

export const queryDocumentAdvanced = async (
  question: string,
  company: string,
  docType = 'annual_report',
): Promise<{ answer: string; mode: string }> => {
  const { data } = await ragApi.get('/query/advanced', { params: { question, company, docType } })
  return data
}
