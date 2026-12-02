import '@fontsource-variable/nunito'
import '@pizza/shared/styles.css'
import './app.css'

import { createQueryClient, refreshCsrfToken, ToastProvider } from '@pizza/shared'
import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import { App } from './App.tsx'

const queryClient = createQueryClient()

void refreshCsrfToken().catch(() => {})

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <ToastProvider>
          <App />
        </ToastProvider>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
