import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { v4 as uuidv4 } from 'uuid'
import type { Message, ChatSession } from '../types'

interface ChatStore {
  sessions: ChatSession[]
  activeSessionId: string | null

  // Actions
  createSession: () => string
  setActiveSession: (id: string) => void
  deleteSession: (id: string) => void
  addMessage: (sessionId: string, message: Omit<Message, 'id'>) => string
  updateMessage: (sessionId: string, messageId: string, content: string, isStreaming?: boolean) => void
  clearMessages: (sessionId: string) => void
  getActiveSession: () => ChatSession | undefined
}

export const useChatStore = create<ChatStore>()(
  persist(
    (set, get) => ({
      sessions: [],
      activeSessionId: null,

      createSession: () => {
        const id = uuidv4()
        const session: ChatSession = {
          id,
          title: 'New conversation',
          messages: [],
          createdAt: new Date(),
          updatedAt: new Date(),
        }
        set((state) => ({
          sessions: [session, ...state.sessions],
          activeSessionId: id,
        }))
        return id
      },

      setActiveSession: (id) => set({ activeSessionId: id }),

      deleteSession: (id) =>
        set((state) => ({
          sessions: state.sessions.filter((s) => s.id !== id),
          activeSessionId:
            state.activeSessionId === id
              ? state.sessions.find((s) => s.id !== id)?.id ?? null
              : state.activeSessionId,
        })),

      addMessage: (sessionId, message) => {
        const id = uuidv4()
        set((state) => ({
          sessions: state.sessions.map((s) =>
            s.id === sessionId
              ? {
                  ...s,
                  messages: [...s.messages, { ...message, id }],
                  updatedAt: new Date(),
                  title:
                    s.messages.length === 0 && message.role === 'user'
                      ? message.content.substring(0, 40)
                      : s.title,
                }
              : s,
          ),
        }))
        return id
      },

      updateMessage: (sessionId, messageId, content, isStreaming) =>
        set((state) => ({
          sessions: state.sessions.map((s) =>
            s.id === sessionId
              ? {
                  ...s,
                  messages: s.messages.map((m) =>
                    m.id === messageId ? { ...m, content, isStreaming: isStreaming ?? false } : m,
                  ),
                }
              : s,
          ),
        })),

      clearMessages: (sessionId) =>
        set((state) => ({
          sessions: state.sessions.map((s) =>
            s.id === sessionId ? { ...s, messages: [], updatedAt: new Date() } : s,
          ),
        })),

      getActiveSession: () => {
        const { sessions, activeSessionId } = get()
        return sessions.find((s) => s.id === activeSessionId)
      },
    }),
    { name: 'fingenius-chat' },
  ),
)
