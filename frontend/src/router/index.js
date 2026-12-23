import { createRouter, createWebHistory } from 'vue-router'
import { auth, clearSession } from '../api/client'
import AppLayout from '../layouts/AppLayout.vue'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    component: AppLayout,
    children: [
      { path: '', redirect: '/dashboard' },
      { path: 'dashboard', name: 'dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '总览看板' } },
      { path: 'devices', name: 'devices', component: () => import('../views/DevicesView.vue'), meta: { title: '设备台账' } },
      { path: 'telemetry', name: 'telemetry', component: () => import('../views/TelemetryView.vue'), meta: { title: '遥测数据' } },
      { path: 'alarms', name: 'alarms', component: () => import('../views/AlarmsView.vue'), meta: { title: '告警中心' } },
      { path: 'commands', name: 'commands', component: () => import('../views/CommandsView.vue'), meta: { title: '指令中心' } },
      { path: 'sims', name: 'sims', component: () => import('../views/SimsView.vue'), meta: { title: 'SIM 卡管理' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  if (!to.meta.public && !auth.token) {
    clearSession()
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.path === '/login' && auth.token) return { path: '/dashboard' }
})

export default router
