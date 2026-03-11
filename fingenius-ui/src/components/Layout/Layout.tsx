import { Outlet, NavLink } from 'react-router-dom'
import { MessageSquare, TrendingUp, PieChart, FileText, BrainCircuit } from 'lucide-react'
import { clsx } from 'clsx'

const navItems = [
  { to: '/chat',       label: 'Chat',      icon: MessageSquare },
  { to: '/research',   label: 'Research',  icon: TrendingUp    },
  { to: '/portfolio',  label: 'Portfolio', icon: PieChart      },
  { to: '/documents',  label: 'Documents', icon: FileText      },
]

export default function Layout() {
  return (
    <div className="flex h-screen bg-slate-950 overflow-hidden">
      {/* Sidebar */}
      <aside className="w-56 bg-slate-900 border-r border-slate-700/50 flex flex-col shrink-0">
        {/* Logo */}
        <div className="p-4 border-b border-slate-700/50">
          <div className="flex items-center gap-2">
            <div className="p-1.5 bg-blue-600 rounded-lg">
              <BrainCircuit className="w-5 h-5 text-white" />
            </div>
            <div>
              <p className="font-bold text-slate-100 text-sm">FinGenius AI</p>
              <p className="text-xs text-slate-500">Spring AI 1.1</p>
            </div>
          </div>
        </div>

        {/* Navigation */}
        <nav className="flex-1 p-3 space-y-1">
          {navItems.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) =>
                clsx(
                  'flex items-center gap-2.5 px-3 py-2 rounded-lg text-sm font-medium transition-colors',
                  isActive
                    ? 'bg-blue-600/20 text-blue-400'
                    : 'text-slate-400 hover:text-slate-100 hover:bg-slate-800',
                )
              }
            >
              <Icon className="w-4 h-4" />
              {label}
            </NavLink>
          ))}
        </nav>

        {/* Footer */}
        <div className="p-3 border-t border-slate-700/50">
          <p className="text-xs text-slate-600 text-center">Built with Spring AI 1.1</p>
          <p className="text-xs text-slate-600 text-center">by Ashish · the100xHuman</p>
        </div>
      </aside>

      {/* Main content */}
      <main className="flex-1 overflow-hidden">
        <Outlet />
      </main>
    </div>
  )
}
