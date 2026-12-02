import '@fontsource-variable/nunito'
import '@pizza/shared/styles.css'
import './app.css'

import { createQueryClient, refreshCsrfToken, RequireRole, ToastProvider } from '@pizza/shared'
import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { BoardPage } from './BoardPage.tsx'
import { LoginPage } from './LoginPage.tsx'

const queryClient = createQueryClient()
void refreshCsrfToken().catch(() => {})

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <ToastProvider className="toast-kitchen">
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/" element={<RequireRole role="EMPLOYEE"><BoardPage /></RequireRole>} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </ToastProvider>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
