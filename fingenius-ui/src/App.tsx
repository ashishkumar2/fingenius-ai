import { Routes, Route, Navigate } from 'react-router-dom'
import Layout from './components/Layout/Layout'
import ChatPage from './pages/ChatPage'
import ResearchPage from './pages/ResearchPage'
import PortfolioPage from './pages/PortfolioPage'
import DocumentsPage from './pages/DocumentsPage'

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Layout />}>
        <Route index element={<Navigate to="/chat" replace />} />
        <Route path="chat" element={<ChatPage />} />
        <Route path="research" element={<ResearchPage />} />
        <Route path="portfolio" element={<PortfolioPage />} />
        <Route path="documents" element={<DocumentsPage />} />
      </Route>
    </Routes>
  )
}
