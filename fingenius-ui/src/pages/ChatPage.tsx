import { useState, useRef, useEffect } from 'react'
import { Send, Plus, Trash2 } from 'lucide-react'
import { clsx } from 'clsx'
import toast from 'react-hot-toast'
import ChatMessage from '../components/Chat/ChatMessage'
import { useChatStore } from '../store/chatStore'
import { createChatStream } from '../services/api'

const SUGGESTED_PROMPTS = [
  'What is HDFC Bank\'s current stock price and PE ratio?',
  'Review my portfolio and suggest rebalancing strategies',
  'Compare TCS, Infosys, and Wipro for a long-term investor',
  'Explain the impact of RBI rate hikes on banking stocks',
  'What are the top Nifty 50 gainers and losers today?',
]

export default function ChatPage() {
  const [input, setInput] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const messagesEndRef = useRef<HTMLDivElement>(null)
  const textareaRef = useRef<HTMLTextAreaElement>(null)

  const {
    sessions,
    activeSessionId,
    createSession,
    setActiveSession,
    deleteSession,
    addMessage,
    updateMessage,
    getActiveSession,
  } = useChatStore()

  const activeSession = getActiveSession()

  useEffect(() => {
    if (!activeSessionId && sessions.length === 0) {
      createSession()
    } else if (!activeSessionId && sessions.length > 0) {
      setActiveSession(sessions[0].id)
    }
  }, [])

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [activeSession?.messages])

  const handleSend = async (text = input.trim()) => {
    if (!text || isLoading) return

    let sessionId = activeSessionId ?? createSession()
    setInput('')

    addMessage(sessionId, { role: 'user', content: text, timestamp: new Date() })

    const assistantMsgId = addMessage(sessionId, {
      role: 'assistant',
      content: '',
      timestamp: new Date(),
      isStreaming: true,
    })

    setIsLoading(true)
    let accumulated = ''

    const stop = createChatStream(
      text,
      sessionId,
      (token) => {
        accumulated += token
        updateMessage(sessionId!, assistantMsgId, accumulated, true)
      },
      () => {
        updateMessage(sessionId!, assistantMsgId, accumulated, false)
        setIsLoading(false)
      },
      (err) => {
        toast.error('Connection error: ' + err.message)
        updateMessage(sessionId!, assistantMsgId, 'Sorry, an error occurred. Please try again.', false)
        setIsLoading(false)
      },
    )

    return () => stop()
  }

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault()
      handleSend()
    }
  }

  return (
    <div className="flex h-full">
      {/* Sessions sidebar */}
      <div className="w-52 border-r border-slate-700/50 bg-slate-900/50 flex flex-col">
        <div className="p-2 border-b border-slate-700/50">
          <button onClick={createSession} className="btn-ghost w-full text-left text-xs flex items-center gap-2">
            <Plus className="w-3.5 h-3.5" /> New chat
          </button>
        </div>
        <div className="flex-1 overflow-y-auto p-2 space-y-1">
          {sessions.map((s) => (
            <div
              key={s.id}
              className={clsx(
                'group flex items-center gap-2 px-2 py-1.5 rounded-lg cursor-pointer text-xs transition-colors',
                activeSessionId === s.id
                  ? 'bg-blue-600/20 text-blue-300'
                  : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200',
              )}
              onClick={() => setActiveSession(s.id)}
            >
              <span className="flex-1 truncate">{s.title}</span>
              <button
                onClick={(e) => { e.stopPropagation(); deleteSession(s.id) }}
                className="opacity-0 group-hover:opacity-100 text-slate-500 hover:text-red-400"
              >
                <Trash2 className="w-3 h-3" />
              </button>
            </div>
          ))}
        </div>
      </div>

      {/* Chat area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Messages */}
        <div className="flex-1 overflow-y-auto p-4 space-y-4">
          {!activeSession?.messages.length && (
            <div className="flex flex-col items-center justify-center h-full gap-6 pb-8">
              <div className="text-center">
                <h2 className="text-lg font-semibold text-slate-200 mb-1">FinGenius AI</h2>
                <p className="text-sm text-slate-500">Your AI-powered financial intelligence assistant</p>
              </div>
              <div className="grid grid-cols-1 gap-2 max-w-lg w-full">
                {SUGGESTED_PROMPTS.map((prompt) => (
                  <button
                    key={prompt}
                    onClick={() => handleSend(prompt)}
                    className="text-left px-3 py-2 bg-slate-800 hover:bg-slate-700 border border-slate-600/50
                               rounded-lg text-xs text-slate-300 transition-colors"
                  >
                    {prompt}
                  </button>
                ))}
              </div>
            </div>
          )}

          {activeSession?.messages.map((msg) => (
            <ChatMessage key={msg.id} message={msg} />
          ))}
          <div ref={messagesEndRef} />
        </div>

        {/* Input */}
        <div className="p-4 border-t border-slate-700/50">
          <div className="flex gap-2 items-end">
            <textarea
              ref={textareaRef}
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyDown}
              rows={1}
              placeholder="Ask about stocks, portfolios, financial documents..."
              className="input flex-1 resize-none min-h-[40px] max-h-32 text-sm py-2.5"
              style={{ height: 'auto' }}
              disabled={isLoading}
            />
            <button
              onClick={() => handleSend()}
              disabled={!input.trim() || isLoading}
              className="btn-primary p-2.5 shrink-0"
            >
              <Send className="w-4 h-4" />
            </button>
          </div>
          <p className="text-xs text-slate-600 mt-1.5 text-center">
            FinGenius AI · Not financial advice · Shift+Enter for new line
          </p>
        </div>
      </div>
    </div>
  )
}
