import { useState } from 'react'
import { Search, TrendingUp, AlertCircle } from 'lucide-react'
import toast from 'react-hot-toast'
import { analyzeStock, compareStocks } from '../services/api'
import type { StockAnalysis } from '../types'
import { clsx } from 'clsx'

function RatingBadge({ rating }: { rating: string }) {
  return (
    <span className={clsx(
      'px-2.5 py-1 rounded-full text-xs font-bold uppercase tracking-wide',
      rating === 'BUY'  && 'bg-emerald-500/20 text-emerald-400 border border-emerald-500/30',
      rating === 'SELL' && 'bg-red-500/20 text-red-400 border border-red-500/30',
      rating === 'HOLD' && 'bg-amber-500/20 text-amber-400 border border-amber-500/30',
    )}>
      {rating}
    </span>
  )
}

function ConfidenceBar({ value }: { value: number }) {
  const pct = Math.round(value * 100)
  return (
    <div className="flex items-center gap-2">
      <div className="flex-1 h-1.5 bg-slate-700 rounded-full overflow-hidden">
        <div
          className={clsx('h-full rounded-full transition-all', pct >= 70 ? 'bg-emerald-500' : pct >= 50 ? 'bg-amber-500' : 'bg-red-500')}
          style={{ width: `${pct}%` }}
        />
      </div>
      <span className="text-xs text-slate-400 w-8">{pct}%</span>
    </div>
  )
}

function AnalysisCard({ analysis }: { analysis: StockAnalysis }) {
  return (
    <div className="card space-y-4">
      <div className="flex items-start justify-between">
        <div>
          <h3 className="font-bold text-slate-100 text-lg">{analysis.ticker}</h3>
          <p className="text-sm text-slate-500">{analysis.sector}</p>
        </div>
        <div className="text-right">
          <RatingBadge rating={analysis.rating} />
          <p className="text-xs text-slate-500 mt-1">Target: ₹{analysis.targetPrice.toLocaleString('en-IN')}</p>
        </div>
      </div>

      <div>
        <p className="text-xs text-slate-500 mb-1">Analyst Confidence</p>
        <ConfidenceBar value={analysis.confidence} />
      </div>

      {analysis.analystSummary && (
        <p className="text-sm text-slate-300 leading-relaxed">{analysis.analystSummary}</p>
      )}

      <div className="grid grid-cols-2 gap-3">
        <div>
          <p className="text-xs font-medium text-red-400 flex items-center gap-1 mb-1">
            <AlertCircle className="w-3 h-3" /> Key Risks
          </p>
          <ul className="space-y-1">
            {analysis.risks.slice(0, 3).map((r, i) => (
              <li key={i} className="text-xs text-slate-400 flex items-start gap-1">
                <span className="text-red-500 mt-0.5">•</span>{r}
              </li>
            ))}
          </ul>
        </div>
        <div>
          <p className="text-xs font-medium text-emerald-400 flex items-center gap-1 mb-1">
            <TrendingUp className="w-3 h-3" /> Catalysts
          </p>
          <ul className="space-y-1">
            {analysis.catalysts.slice(0, 3).map((c, i) => (
              <li key={i} className="text-xs text-slate-400 flex items-start gap-1">
                <span className="text-emerald-500 mt-0.5">•</span>{c}
              </li>
            ))}
          </ul>
        </div>
      </div>
    </div>
  )
}

export default function ResearchPage() {
  const [ticker, setTicker] = useState('')
  const [riskProfile, setRiskProfile] = useState('moderate')
  const [analyses, setAnalyses] = useState<StockAnalysis[]>([])
  const [loading, setLoading] = useState(false)

  const handleAnalyze = async () => {
    if (!ticker.trim()) return
    setLoading(true)
    try {
      const result = await analyzeStock(ticker.trim().toUpperCase(), riskProfile)
      setAnalyses([result])
    } catch (e) {
      toast.error('Analysis failed — ensure the backend is running')
    } finally {
      setLoading(false)
    }
  }

  const handleCompare = async () => {
    const tickers = ['HDFCBANK.NS', 'ICICIBANK.NS', 'KOTAKBANK.NS']
    setLoading(true)
    try {
      const results = await compareStocks(tickers)
      setAnalyses(results)
    } catch (e) {
      toast.error('Comparison failed')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="h-full overflow-y-auto p-6">
      <div className="max-w-3xl mx-auto">
        <h1 className="text-xl font-bold text-slate-100 mb-1">Stock Research</h1>
        <p className="text-sm text-slate-500 mb-6">AI-powered analysis with structured output via Spring AI</p>

        {/* Search */}
        <div className="card mb-6">
          <div className="flex gap-3 flex-wrap">
            <div className="flex-1 min-w-40">
              <input
                type="text"
                value={ticker}
                onChange={(e) => setTicker(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && handleAnalyze()}
                placeholder="HDFCBANK.NS"
                className="input w-full text-sm"
              />
            </div>
            <select
              value={riskProfile}
              onChange={(e) => setRiskProfile(e.target.value)}
              className="input text-sm"
            >
              <option value="conservative">Conservative</option>
              <option value="moderate">Moderate</option>
              <option value="aggressive">Aggressive</option>
            </select>
            <button onClick={handleAnalyze} disabled={loading} className="btn-primary flex items-center gap-2">
              <Search className="w-4 h-4" />
              {loading ? 'Analyzing...' : 'Analyze'}
            </button>
            <button onClick={handleCompare} disabled={loading} className="btn-ghost text-sm border border-slate-600">
              Compare Banks
            </button>
          </div>
        </div>

        {/* Results */}
        <div className="space-y-4">
          {analyses.map((a) => <AnalysisCard key={a.ticker} analysis={a} />)}
        </div>

        {!analyses.length && !loading && (
          <div className="text-center py-12 text-slate-600">
            <TrendingUp className="w-10 h-10 mx-auto mb-3 opacity-30" />
            <p className="text-sm">Enter a ticker and click Analyze to get AI-powered research</p>
          </div>
        )}
      </div>
    </div>
  )
}
