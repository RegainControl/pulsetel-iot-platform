<template>
  <div>
    <div class="toolbar">
      <div>
        <div style="font-size:19px;font-weight:700">SIM 卡管理</div>
        <div class="small muted">蜂窝连接 ICCID / IMSI / APN 台账与流量配额核销</div>
      </div>
      <div class="spacer" />
      <button class="btn" @click="load">刷新</button>
    </div>

    <div class="kpi-grid">
      <div class="card kpi"><div class="kpi-label">SIM 总数</div><div class="kpi-value">{{ sims.length }}</div><div class="kpi-sub">蜂窝资产</div></div>
      <div class="card kpi"><div class="kpi-label">活跃 SIM</div><div class="kpi-value" style="color:var(--green)">{{ count('ACTIVE') }}</div><div class="kpi-sub">可正常通信</div></div>
      <div class="card kpi"><div class="kpi-label">暂停 / 耗尽</div><div class="kpi-value" style="color:var(--amber)">{{ count('SUSPENDED') + count('EXHAUSTED') }}</div><div class="kpi-sub">需运维关注</div></div>
      <div class="card kpi"><div class="kpi-label">累计流量</div><div class="kpi-value">{{ totalUsed }} <span class="small muted">MB</span></div><div class="kpi-sub">配额 {{ totalLimit }} MB</div></div>
    </div>

    <div class="card">
      <div class="table-wrap">
        <table>
          <thead><tr><th>ICCID</th><th>IMSI</th><th>运营商</th><th>APN</th><th>套餐</th><th>流量使用</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-if="!sims.length"><td colspan="8" class="empty">暂无 SIM 卡数据</td></tr>
            <tr v-for="s in sims" :key="s.iccid">
              <td class="mono" style="color:var(--accent)">{{ s.iccid }}</td>
              <td class="mono small">{{ s.imsi }}</td>
              <td>{{ s.operator }}</td>
              <td class="mono small">{{ s.apn }}</td>
              <td class="small">{{ s.planName || '标准套餐' }} · {{ s.dataLimitMb }} MB</td>
              <td>
                <div class="flex">
                  <div class="progress"><i :class="pct(s) > 90 ? 'danger' : pct(s) > 70 ? 'warn' : ''" :style="{ width: Math.min(100, pct(s)) + '%' }" /></div>
                  <span class="small">{{ s.dataUsedMb }} MB ({{ pct(s) }}%)</span>
                </div>
              </td>
              <td><StatusBadge :value="s.status" /></td>
              <td>
                <select class="select" style="width:130px" :value="s.status" @change="changeStatus(s, $event.target.value)">
                  <option v-for="st in ['ACTIVE','SUSPENDED','EXHAUSTED']" :key="st" :value="st">{{ st }}</option>
                </select>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api, toast } from '../api/client'
import StatusBadge from '../components/StatusBadge.vue'

const sims = ref([])
const count = (status) => sims.value.filter((s) => s.status === status).length
const totalUsed = computed(() => sims.value.reduce((a, s) => a + (s.dataUsedMb || 0), 0))
const totalLimit = computed(() => sims.value.reduce((a, s) => a + (s.dataLimitMb || 0), 0))
const pct = (s) => s.dataLimitMb ? Math.round((s.dataUsedMb || 0) * 100 / s.dataLimitMb) : 0

async function load() {
  try { sims.value = (await api.sims()).data }
  catch (e) { toast(e.message, 'error') }
}

async function changeStatus(s, status) {
  try {
    const updated = (await api.updateSimStatus(s.iccid, status)).data
    Object.assign(s, updated)
    toast(`SIM ${s.iccid.slice(-4)} 状态已更新为 ${status}`)
  } catch (e) { toast(e.message, 'error'); load() }
}

onMounted(load)
</script>
