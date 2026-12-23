<template>
  <div class="login-shell">
    <section class="login-hero">
      <div>
        <div class="brand" style="padding-left:0;border:0">
          <div class="brand-mark">P</div>
          <div><div class="brand-title">PulseTel</div><div class="brand-sub">IoT &amp; Telecom Command Center</div></div>
        </div>
        <h1>面向电信与物联网设备的<br />实时运维控制台</h1>
        <p>统一纳管网关、RTU、CPE、传感器与蜂窝 SIM 卡，打通 MQTT 遥测接入、规则告警、下行指令与实时可视化。</p>
        <div class="login-features">
          <div class="login-feature"><b>MQTT 遥测管线</b><span>设备上报 → MySQL 落库 + Redis 缓存</span></div>
          <div class="login-feature"><b>电信 SIM 计量</b><span>ICCID / APN / 流量配额自动核销</span></div>
          <div class="login-feature"><b>规则告警引擎</b><span>阈值分级、冷却去重、确认闭环</span></div>
          <div class="login-feature"><b>实时 SSE 推送</b><span>跨实例 Redis Pub/Sub 事件广播</span></div>
        </div>
      </div>
      <div class="small muted">Spring Boot 3.3 · MySQL 8 · Redis 7 · MQTT · Vue 3</div>
    </section>

    <section class="login-form-wrap">
      <div class="card login-card">
        <h2>登录控制台</h2>
        <div class="hint">使用管理员或运维账号进入 PulseTel 运维平台</div>
        <form @submit.prevent="submit">
          <div class="field">
            <label>用户名</label>
            <input v-model="username" class="input" placeholder="admin" autocomplete="username" required />
          </div>
          <div class="field">
            <label>密码</label>
            <input v-model="password" class="input" type="password" placeholder="••••••" autocomplete="current-password" required />
          </div>
          <div v-if="error" class="small" style="color:var(--red);margin-bottom:12px">{{ error }}</div>
          <button class="btn btn-primary" style="width:100%;padding:10px" :disabled="loading">
            {{ loading ? '登录中...' : '登录' }}
          </button>
        </form>
        <div class="small muted" style="margin-top:16px">
          演示账号与密码由初始化脚本生成，请查看项目根目录 <code>.env</code> 或初始化输出。
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, setSession, toast } from '../api/client'

const router = useRouter()
const route = useRoute()
const username = ref('admin')
const password = ref('')
const loading = ref(false)
const error = ref('')

async function submit() {
  loading.value = true
  error.value = ''
  try {
    const res = await api.login(username.value, password.value)
    setSession(res.data.token, res.data.username, res.data.role)
    toast(`欢迎回来，${res.data.username}`)
    router.replace(route.query.redirect || '/dashboard')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
</script>
