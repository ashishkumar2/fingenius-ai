import { useState, useRef } from 'react'
import { Upload, Search, FileText, CheckCircle, Loader } from 'lucide-react'
import toast from 'react-hot-toast'
import { ingestDocument, queryDocument, queryDocumentAdvanced } from '../services/api'
import type { DocumentType } from '../types'
import ReactMarkdown from 'react-markdown'

const DOC_TYPES: { value: DocumentType; label: string }[] = [
  { value: 'annual_report',   label: 'Annual Report' },
  { value: 'rbi_circular',    label: 'RBI Circular' },
  { value: 'sebi_filing',     label: 'SEBI Filing' },
  { value: 'earnings_call',   label: 'Earnings Call Transcript' },
  { value: 'research_report', label: 'Research Report' },
]

export default function DocumentsPage() {
  const [uploading, setUploading] = useState(false)
  const [uploadDone, setUploadDone] = useState(false)
  const [company, setCompany] = useState('')
  const [docType, setDocType] = useState<DocumentType>('annual_report')
  const [fiscalYear, setFiscalYear] = useState('FY25')
  const [file, setFile] = useState<File | null>(null)

  const [queryText, setQueryText] = useState('')
  const [queryCompany, setQueryCompany] = useState('')
  const [answer, setAnswer] = useState('')
  const [querying, setQuerying] = useState(false)
  const [advancedMode, setAdvancedMode] = useState(false)

  const fileRef = useRef<HTMLInputElement>(null)

  const handleUpload = async () => {
    if (!file || !company) { toast.error('Select a file and enter company name'); return }
    setUploading(true)
    try {
      await ingestDocument({ file, company, docType, fiscalYear })
      setUploadDone(true)
      toast.success(`${file.name} ingested successfully`)
    } catch {
      toast.error('Upload failed — ensure the RAG service is running on port 8081')
    } finally {
      setUploading(false)
    }
  }

  const handleQuery = async () => {
    if (!queryText || !queryCompany) { toast.error('Enter a question and company name'); return }
    setQuerying(true)
    try {
      const fn = advancedMode ? queryDocumentAdvanced : queryDocument
      const result = await fn(queryText, queryCompany, docType)
      setAnswer(result.answer)
    } catch {
      toast.error('Query failed')
    } finally {
      setQuerying(false)
    }
  }

  return (
    <div className="h-full overflow-y-auto p-6">
      <div className="max-w-3xl mx-auto space-y-6">
        <div>
          <h1 className="text-xl font-bold text-slate-100 mb-1">Financial Documents</h1>
          <p className="text-sm text-slate-500">Upload and query financial documents via RAG (ETL → PGVector)</p>
        </div>

        {/* Upload section */}
        <div className="card space-y-4">
          <h2 className="text-sm font-semibold text-slate-200 flex items-center gap-2">
            <Upload className="w-4 h-4 text-blue-400" /> Ingest Document
          </h2>

          <div className="grid grid-cols-2 gap-3">
            <input type="text" value={company} onChange={(e) => setCompany(e.target.value)}
              placeholder="Company name (e.g. HDFC Bank)" className="input text-sm col-span-2" />
            <select value={docType} onChange={(e) => setDocType(e.target.value as DocumentType)} className="input text-sm">
              {DOC_TYPES.map((d) => <option key={d.value} value={d.value}>{d.label}</option>)}
            </select>
            <input type="text" value={fiscalYear} onChange={(e) => setFiscalYear(e.target.value)}
              placeholder="Fiscal year (e.g. FY25)" className="input text-sm" />
          </div>

          <div
            onClick={() => fileRef.current?.click()}
            className="border-2 border-dashed border-slate-600 hover:border-blue-500 rounded-lg p-6 text-center cursor-pointer transition-colors"
          >
            <FileText className="w-8 h-8 text-slate-500 mx-auto mb-2" />
            {file ? (
              <p className="text-sm text-slate-300">{file.name} ({(file.size / 1024 / 1024).toFixed(1)} MB)</p>
            ) : (
              <p className="text-sm text-slate-500">Click to select PDF, DOCX, or XLSX (max 50 MB)</p>
            )}
            <input ref={fileRef} type="file" accept=".pdf,.docx,.xlsx,.html,.txt" className="hidden"
              onChange={(e) => { setFile(e.target.files?.[0] ?? null); setUploadDone(false) }} />
          </div>

          <button onClick={handleUpload} disabled={uploading || !file || !company} className="btn-primary w-full flex items-center justify-center gap-2">
            {uploading ? <Loader className="w-4 h-4 animate-spin" /> : uploadDone ? <CheckCircle className="w-4 h-4" /> : <Upload className="w-4 h-4" />}
            {uploading ? 'Ingesting...' : uploadDone ? 'Ingested Successfully' : 'Ingest Document'}
          </button>
        </div>

        {/* Query section */}
        <div className="card space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-slate-200 flex items-center gap-2">
              <Search className="w-4 h-4 text-emerald-400" /> Query Documents (RAG)
            </h2>
            <label className="flex items-center gap-2 text-xs text-slate-400 cursor-pointer">
              <input type="checkbox" checked={advancedMode} onChange={(e) => setAdvancedMode(e.target.checked)}
                className="rounded" />
              Modular RAG + Query Rewriting
            </label>
          </div>

          <input type="text" value={queryCompany} onChange={(e) => setQueryCompany(e.target.value)}
            placeholder="Company to query (e.g. HDFC Bank)" className="input text-sm w-full" />

          <textarea value={queryText} onChange={(e) => setQueryText(e.target.value)}
            placeholder="What is the NPA ratio for FY24? What is the management guidance?"
            rows={3} className="input text-sm w-full resize-none" />

          <button onClick={handleQuery} disabled={querying || !queryText || !queryCompany}
            className="btn-primary w-full flex items-center justify-center gap-2">
            {querying ? <Loader className="w-4 h-4 animate-spin" /> : <Search className="w-4 h-4" />}
            {querying ? 'Searching...' : 'Search Documents'}
          </button>

          {answer && (
            <div className="bg-slate-800/50 rounded-lg p-4 border border-slate-700/50">
              <p className="text-xs text-slate-500 mb-2">
                Answer {advancedMode ? '(Modular RAG + Query Rewriting)' : '(Simple RAG)'}
              </p>
              <div className="prose prose-invert prose-sm max-w-none">
                <ReactMarkdown>{answer}</ReactMarkdown>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
