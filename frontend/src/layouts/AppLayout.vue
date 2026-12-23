<template>
  <div class="shell">
    <aside class="sidebar">
      <div class="brand">
        <div class="brand-mark">P</div>
        <div>
          <div class="brand-title">PulseTel</div>
          <div class="brand-sub">IoT &amp; Telecom NOC</div>
        </div>
      </div>
      <nav class="nav">
        <div class="nav-section">监控</div>
        <router-link class="nav-item" to="/dashboard" active-class="active">
          <svg class="nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg>
          <span>总览看板</span>
        </router-link>
        <router-link class="nav-item" to="/telemetry" active-class="active">
          <svg class="nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 17l5-5 4 3 5-8 4 4"/><path d="M3 21h18"/></svg>
          <span>遥测数据</span>
        </router-link>
        <div class="nav-section">资产与运维</div>
        <router-link class="nav-item" to="/devices" active-class="active">
          <svg class="nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="4" y="4" width="16" height="16" rx="2"/><path d="M9 9h6v6H9zM9 1v3M15 1v3M9 20v3M15 20v3"/></svg>
          <span>设备台账</span>
        </router-link>
        <router-link class="nav-item" to="/sims" active-class="active">
          <svg class="nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="5" y="2" width="14" height="20" rx="2"/><path d="M9 7h6M9 11h6M9 15h3"/></svg>
          <span>SIM 卡管理</span>
        </router-link>
        <div class="nav-section">事件与控制</div>
        <router-link class="nav-item" to="/alarms" active-class="active">
          <svg class="nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3a7 7 0 0 0-7 7v5l-2 3h18l-2-3v-5a7 7 0 0 0-7-7z"/><path d="M10 21h4"/></svg>
          <span>告警中心</span>
          <span v-if="activeAlarms > 0" class="nav-badge">{{ activeAlarms }}</span>
        </router-link>
        <router-link class="nav-item" to="/commands" active-class="active">
          <svg class="nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12h16M14 6l6 6-6 6"/></svg>
          <span>指令中心</span>
        </router-link>
      </nav>
      <div class="sidebar-foot">PulseTel v1.0 · Spring Boot + Vue 3</div>
    </aside>

    <div class="main">
      <header class="topbar">
        <div class="crumb"><span>工作空间 /</span>{{ $route.meta.title || '控制台' }}</div>
        <div class="topbar-right">
          <div class="live-chip" :title="`已接收 ${realtime.eventCount} 条实时事件`">
            <i class="live-dot" :class="{ on: realtime.connected }" />
            {{ realtime.connected ? '实时流已连接' : '实时流断开' }}
          </div>
          <div class="user-chip">
            <div class="avatar">{{ (auth.username || 'A')[0] }}</div>
            <div>
              <div class="small" style="font-weight:600">{{ auth.username || 'admin' }}</div>
              <div class="small muted" style="font-size:11px">{{ auth.role || 'ADMIN' }}</div>
            </div>
          </div>
          <button class="btn btn-ghost btn-sm" @click="logout">退出</button>
        </div>
      </header>
      <main class="page"><router-view /></main>
    </div>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api, auth, clearSession, toast } from '../api/client'
import { realtime, connectRealtime, disconnectRealtime } from '../api/realtime'

const router = useRouter()
const activeAlarms = ref(0)
let poll = null

async function refreshBadge() {
  try {
    const res = await api.overview()
    activeAlarms.value = res.data.activeAlarms || 0
  } catch { /* ignore transient errors */ }
}

function logout() {
  disconnectRealtime()
  clearInterval(poll)
  clearSession()
  router.push('/login')
  toast('已退出登录', 'info')
}

onMounted(() => {
  connectRealtime()
  refreshBadge()
  poll = setInterval(refreshBadge, 15000)
})
onBeforeUnmount(() => {
  disconnectRealtime()
  clearInterval(poll)
})
</script>
