import { useState } from 'react'
import { PieChart, Pie, Cell, Tooltip, ResponsiveContainer } from 'recharts'
import { TrendingUp, TrendingDown, RefreshCw } from 'lucide-react'
import { clsx } from 'clsx'
import toast from 'react-hot-toast'
import { getPortfolioReview } from '../services/api'
import ReactMarkdown from 'react-markdown'

// Mock portfolio data — in production this comes from the backend tool call
const MOCK_HOLDINGS = [
  { ticker: 'HDFCBANK.NS', name: 'HDFC Bank',    qty: 50,  avgBuy: 1450, current: 1620.45, allocation: 35.2 },
  { ticker: 'TCS.NS',      name: 'TCS',           qty: 20,  avgBuy: 3600, current: 3842.10, allocation: 33.4 },
  { ticker: 'RELIANCE.NS', name: 'Reliance',      qty: 30,  avgBuy: 2700, current: 2905.30, allocation: 31.4 },
]

const PIE_COLORS = ['#3b82f6', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6']

export default function PortfolioPage() {
  const [review, setReview] = useState('')
  const [loading, setLoading] = useState(false)

  const totalInvested = MOCK_HOLDINGS.reduce((s, h) => s + h.qty * h.avgBuy, 0)
  const currentValue  = MOCK_HOLDINGS.reduce((s, h) => s + h.qty * h.current, 0)
  const totalPnl      = currentValue - totalInvested
  const totalPct      = (totalPnl / totalInvested) * 100

  const handleReview = async () => {
    setLoading(true)
    try {
      const result = await getPortfolioReview('user-123')
      setReview(result.review)
    } catch {
      toast.error('Review failed — ensure the backend is running')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="h-full overflow-y-auto p-6">
      <div className="max-w-4xl mx-auto">
        <div className="flex items-center justify-between mb-6">
          <div>
            <h1 className="text-xl font-bold text-slate-100">Portfolio</h1>
            <p className="text-sm text-slate-500">Real-time P&L with AI review</p>
          </div>
          <button onClick={handleReview} disabled={loading} className="btn-primary flex items-center gap-2 text-sm">
            <RefreshCw className={clsx('w-4 h-4', loading && 'animate-spin')} />
            {loading ? 'Reviewing...' : 'AI Review'}
          </button>
        </div>

        {/* Summary cards */}
        <div className="grid grid-cols-3 gap-4 mb-6">
          {[
            { label: 'Invested',      value: `₹${totalInvested.toLocaleString('en-IN', { maximumFractionDigits: 0 })}`, sub: '' },
            { label: 'Current Value', value: `₹${currentValue.toLocaleString('en-IN', { maximumFractionDigits: 0 })}`,  sub: '' },
            { label: 'Total P&L',     value: `₹${totalPnl.toLocaleString('en-IN', { maximumFractionDigits: 0 })}`,      sub: `${totalPct.toFixed(2)}%`, positive: totalPnl >= 0 },
          ].map((item) => (
            <div key={item.label} className="card text-center">
              <p className="text-xs text-slate-500 mb-1">{item.label}</p>
              <p className={clsx(
                'text-lg font-bold',
                'positive' in item ? (item.positive ? 'text-emerald-400' : 'text-red-400') : 'text-slate-100',
              )}>
                {item.value}
              </p>
              {item.sub && (
                <p className={clsx('text-xs', totalPnl >= 0 ? 'text-emerald-500' : 'text-red-500')}>{item.sub}</p>
              )}
            </div>
          ))}
        </div>

        <div className="grid grid-cols-5 gap-4 mb-6">
          {/* Holdings table */}
          <div className="col-span-3 card">
            <h2 className="text-sm font-semibold text-slate-200 mb-3">Holdings</h2>
            <table className="w-full text-xs">
              <thead>
                <tr className="text-slate-500 border-b border-slate-700">
                  <th className="pb-2 text-left">Stock</th>
                  <th className="pb-2 text-right">Qty</th>
                  <th className="pb-2 text-right">Avg</th>
                  <th className="pb-2 text-right">LTP</th>
                  <th className="pb-2 text-right">P&L</th>
                </tr>
              </thead>
              <tbody>
                {MOCK_HOLDINGS.map((h) => {
                  const pnl = (h.current - h.avgBuy) * h.qty
                  const pct = ((h.current - h.avgBuy) / h.avgBuy) * 100
                  return (
                    <tr key={h.ticker} className="border-b border-slate-800">
                      <td className="py-2">
                        <p className="font-medium text-slate-200">{h.name}</p>
                        <p className="text-slate-600">{h.ticker}</p>
                      </td>
                      <td className="py-2 text-right text-slate-300">{h.qty}</td>
                      <td className="py-2 text-right text-slate-300">₹{h.avgBuy.toLocaleString()}</td>
                      <td className="py-2 text-right text-slate-300">₹{h.current.toLocaleString()}</td>
                      <td className={clsx('py-2 text-right font-medium', pnl >= 0 ? 'text-emerald-400' : 'text-red-400')}>
                        <div className="flex items-center justify-end gap-1">
                          {pnl >= 0 ? <TrendingUp className="w-3 h-3" /> : <TrendingDown className="w-3 h-3" />}
                          {pct.toFixed(1)}%
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          {/* Allocation chart */}
          <div className="col-span-2 card">
            <h2 className="text-sm font-semibold text-slate-200 mb-3">Allocation</h2>
            <ResponsiveContainer width="100%" height={150}>
              <PieChart>
                <Pie data={MOCK_HOLDINGS} dataKey="allocation" nameKey="name" cx="50%" cy="50%" innerRadius={40} outerRadius={65}>
                  {MOCK_HOLDINGS.map((_, i) => <Cell key={i} fill={PIE_COLORS[i % PIE_COLORS.length]} />)}
                </Pie>
                <Tooltip formatter={(v: number) => `${v.toFixed(1)}%`} contentStyle={{ background: '#1e293b', border: '1px solid #334155', borderRadius: 8 }} />
              </PieChart>
            </ResponsiveContainer>
            <div className="space-y-1 mt-2">
              {MOCK_HOLDINGS.map((h, i) => (
                <div key={h.ticker} className="flex items-center gap-2 text-xs">
                  <div className="w-2 h-2 rounded-full" style={{ background: PIE_COLORS[i] }} />
                  <span className="text-slate-400 flex-1">{h.name}</span>
                  <span className="text-slate-300">{h.allocation}%</span>
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* AI Review */}
        {review && (
          <div className="card">
            <h2 className="text-sm font-semibold text-slate-200 mb-3">AI Portfolio Review</h2>
            <div className="prose prose-invert prose-sm max-w-none">
              <ReactMarkdown>{review}</ReactMarkdown>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}
