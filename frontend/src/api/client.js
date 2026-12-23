import axios from 'axios'
import { reactive } from 'vue'

const TOKEN_KEY = 'pulsetel_token'
const USER_KEY = 'pulsetel_user'

export const auth = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  username: localStorage.getItem(USER_KEY) || '',
  role: ''
})

export function setSession(token, username, role) {
  auth.token = token
  auth.username = username
  auth.role = role || ''
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, username)
}

export function clearSession() {
  auth.token = ''
  auth.username = ''
  auth.role = ''
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  timeout: 20000
})

http.interceptors.request.use((config) => {
  if (auth.token) config.headers.Authorization = `Bearer ${auth.token}`
  return config
})

http.interceptors.response.use(
  (response) => response.data?.success === false
    ? Promise.reject(new Error(response.data.message || 'Request failed'))
    : response.data,
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      clearSession()
      if (window.location.pathname !== '/login') window.location.href = '/login'
    }
    const msg = error.response?.data?.message || error.message || 'Network error'
    return Promise.reject(new Error(msg))
  }
)

// Unified toast queue
export const toasts = reactive([])
export function toast(message, type = 'success') {
  const id = Date.now() + Math.random()
  toasts.push({ id, message, type })
  setTimeout(() => {
    const idx = toasts.findIndex((t) => t.id === id)
    if (idx >= 0) toasts.splice(idx, 1)
  }, 3500)
}

export const api = {
  login: (username, password) => http.post('/api/v1/auth/login', { username, password }),
  overview: () => http.get('/api/v1/dashboard/overview'),

  devices: (params = {}) => http.get('/api/v1/devices', { params }),
  device: (id) => http.get(`/api/v1/devices/${encodeURIComponent(id)}`),
  createDevice: (body) => http.post('/api/v1/devices', body),
  deleteDevice: (id) => http.delete(`/api/v1/devices/${encodeURIComponent(id)}`),

  latest: (id) => http.get(`/api/v1/telemetry/${encodeURIComponent(id)}/latest`),
  history: (id, params = {}) => http.get(`/api/v1/telemetry/${encodeURIComponent(id)}/history`, { params }),
  aggregate: (hours = 24) => http.get('/api/v1/telemetry/aggregate', { params: { hours } }),
  ingest: (id, body) => http.post(`/api/v1/telemetry/${encodeURIComponent(id)}/ingest`, body),

  alarms: (status) => http.get('/api/v1/alarms', { params: status ? { status } : {} }),
  ackAlarm: (id) => http.post(`/api/v1/alarms/${id}/ack`),
  resolveAlarm: (id) => http.post(`/api/v1/alarms/${id}/resolve`),
  rules: () => http.get('/api/v1/alarms/rules'),
  createRule: (body) => http.post('/api/v1/alarms/rules', body),
  toggleRule: (id, enabled) => http.patch(`/api/v1/alarms/rules/${id}/toggle`, null, { params: { enabled } }),
  deleteRule: (id) => http.delete(`/api/v1/alarms/rules/${id}`),

  commands: (deviceId) => http.get('/api/v1/commands', { params: deviceId ? { deviceId } : {} }),
  sendCommand: (body) => http.post('/api/v1/commands', body),

  sims: () => http.get('/api/v1/sims'),
  updateSimStatus: (iccid, status) => http.patch(`/api/v1/sims/${encodeURIComponent(iccid)}/status`, null, { params: { status } })
}

export default http
