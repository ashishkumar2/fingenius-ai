// ────────────────────────────────────────────────────────
// Chat & Messaging
// ────────────────────────────────────────────────────────
export type MessageRole = 'user' | 'assistant' | 'system'

export interface Message {
  id: string
  role: MessageRole
  content: string
  timestamp: Date
  isStreaming?: boolean
}

export interface ChatSession {
  id: string
  title: string
  messages: Message[]
  createdAt: Date
  updatedAt: Date
}

// ────────────────────────────────────────────────────────
// Stock & Portfolio
// ────────────────────────────────────────────────────────
export interface StockQuote {
  ticker: string
  companyName: string
  currentPrice: number
  bid: number
  ask: number
  dayHigh: number
  dayLow: number
  fiftyTwoWeekHigh: number
  fiftyTwoWeekLow: number
  peRatio: number
  volume: number
  marketCap: number
  changePercent: number
  timestamp: string
}

export interface StockAnalysis {
  ticker: string
  rating: 'BUY' | 'HOLD' | 'SELL'
  targetPrice: number
  confidence: number
  risks: string[]
  catalysts: string[]
  sector: string
  analystSummary: string
}

export interface PortfolioHolding {
  ticker: string
  companyName: string
  quantity: number
  avgBuyPrice: number
  currentPrice: number
  pnl: number
  pnlPercent: number
  allocation: number
}

export interface Portfolio {
  userId: string
  holdings: PortfolioHolding[]
  totalInvested: number
  currentValue: number
  totalPnl: number
  totalPnlPercent: number
}

// ────────────────────────────────────────────────────────
// Documents & RAG
// ────────────────────────────────────────────────────────
export type DocumentType =
  | 'annual_report'
  | 'rbi_circular'
  | 'sebi_filing'
  | 'earnings_call'
  | 'research_report'

export interface DocumentUpload {
  company: string
  docType: DocumentType
  fiscalYear: string
  file: File
}

// ────────────────────────────────────────────────────────
// API Responses
// ────────────────────────────────────────────────────────
export interface ApiError {
  status: string
  message: string
}
