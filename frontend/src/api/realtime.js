import { reactive } from 'vue'
import { auth } from './client'

export const realtime = reactive({
  connected: false,
  lastEvent: null,
  eventCount: 0
})

const listeners = new Set()
let source = null

export function onRealtimeEvent(fn) {
  listeners.add(fn)
  return () => listeners.delete(fn)
}

export function connectRealtime() {
  if (source || !auth.token) return
  const url = `/api/v1/stream/events?token=${encodeURIComponent(auth.token)}`
  source = new EventSource(url)

  source.addEventListener('connected', () => {
    realtime.connected = true
  })
  source.addEventListener('message', (evt) => {
    realtime.connected = true
    realtime.eventCount++
    try {
      const data = JSON.parse(evt.data)
      realtime.lastEvent = data
      listeners.forEach((fn) => fn(data))
    } catch {
      // ignore malformed frames
    }
  })
  source.onerror = () => {
    realtime.connected = false
  }
}

export function disconnectRealtime() {
  if (source) {
    source.close()
    source = null
  }
  realtime.connected = false
}
