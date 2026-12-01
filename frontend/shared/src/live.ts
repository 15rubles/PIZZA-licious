import { useEffect, useRef, useState } from 'react'
import type { OrderUpdatedEvent } from './types.ts'

export type LiveState = 'connecting' | 'live' | 'offline'

export function useLiveUpdates(
  url: string | null,
  eventName: 'order' | 'status',
  onEvent: (event: OrderUpdatedEvent | null) => void,
): LiveState {
  const [state, setState] = useState<LiveState>('connecting')
  const handler = useRef(onEvent)
  useEffect(() => {
    handler.current = onEvent
  })

  useEffect(() => {
    if (!url) return
    const source = new EventSource(url, { withCredentials: true })
    setState('connecting')

    source.addEventListener('connected', () => {
      setState('live')
      handler.current(null)
    })
    source.addEventListener(eventName, (message) => {
      try {
        handler.current(JSON.parse((message as MessageEvent<string>).data) as OrderUpdatedEvent)
      } catch {
        handler.current(null)
      }
    })
    source.onerror = () => {
      setState(source.readyState === EventSource.CLOSED ? 'offline' : 'connecting')
    }
    return () => source.close()
  }, [url, eventName])

  return url ? state : 'offline'
}
