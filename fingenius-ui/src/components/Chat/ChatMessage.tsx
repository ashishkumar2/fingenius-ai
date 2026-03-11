import ReactMarkdown from 'react-markdown'
import { BrainCircuit, User } from 'lucide-react'
import { clsx } from 'clsx'
import type { Message } from '../../types'

interface Props {
  message: Message
}

export default function ChatMessage({ message }: Props) {
  const isAssistant = message.role === 'assistant'

  return (
    <div className={clsx('flex gap-3 group', isAssistant ? 'items-start' : 'items-start justify-end')}>
      {isAssistant && (
        <div className="shrink-0 w-7 h-7 bg-blue-600 rounded-lg flex items-center justify-center mt-0.5">
          <BrainCircuit className="w-4 h-4 text-white" />
        </div>
      )}

      <div
        className={clsx(
          'max-w-[80%] rounded-2xl px-4 py-2.5 text-sm',
          isAssistant
            ? 'bg-slate-800 text-slate-100 rounded-tl-sm'
            : 'bg-blue-600 text-white rounded-tr-sm',
        )}
      >
        {isAssistant ? (
          <div className="prose prose-invert prose-sm max-w-none prose-p:leading-relaxed prose-pre:bg-slate-900">
            <ReactMarkdown>{message.content}</ReactMarkdown>
            {message.isStreaming && (
              <span className="inline-block w-1.5 h-4 bg-blue-400 ml-0.5 animate-pulse rounded-sm" />
            )}
          </div>
        ) : (
          <p className="leading-relaxed whitespace-pre-wrap">{message.content}</p>
        )}
      </div>

      {!isAssistant && (
        <div className="shrink-0 w-7 h-7 bg-slate-700 rounded-lg flex items-center justify-center mt-0.5">
          <User className="w-4 h-4 text-slate-300" />
        </div>
      )}
    </div>
  )
}
