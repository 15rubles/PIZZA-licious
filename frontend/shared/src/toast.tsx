import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { Icon } from './art.tsx'

interface ToastMessage {
  id: number
  text: ReactNode
}

const ToastContext = createContext<(text: ReactNode) => void>(() => {})

export function ToastProvider({ children, className = '' }: { children: ReactNode; className?: string }) {
  const [toast, setToast] = useState<ToastMessage | null>(null)
  const show = useCallback((text: ReactNode) => setToast({ id: Date.now(), text }), [])

  useEffect(() => {
    if (!toast) return
    const timer = setTimeout(() => setToast(null), 6000)
    return () => clearTimeout(timer)
  }, [toast])

  return (
    <ToastContext.Provider value={show}>
      {children}
      <div role="status" aria-live="polite">
        {toast && (
          <div className={'toast ' + className} key={toast.id}>
            <Icon name="warning" size={22} />
            <span>{toast.text}</span>
            <button type="button" aria-label="Dismiss" onClick={() => setToast(null)}>
              <Icon name="close" size={18} />
            </button>
          </div>
        )}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  return useContext(ToastContext)
}
