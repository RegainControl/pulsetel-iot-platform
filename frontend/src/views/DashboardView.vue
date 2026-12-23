<template>
  <div>
    <div class="toolbar">
      <div>
        <div style="font-size:19px;font-weight:700">运行总览</div>
        <div class="small muted">设备在线率、蜂窝 SIM 用量、遥测吞吐与实时告警</div>
      </div>
      <div class="spacer" />
      <button class="btn" @click="load">刷新</button>
    </div>

    <div class="kpi-grid">
      <div class="card kpi">
        <div class="kpi-label">设备总数</div>
        <div class="kpi-value">{{ kpi.totalDevices ?? '-' }}</div>
        <div class="kpi-sub">在线 {{ kpi.onlineDevices ?? 0 }} · 离线 {{ kpi.offlineDevices ?? 0 }}</div>
      </div>
      <div class="card kpi">
        <div class="kpi-label">在线率</div>
        <div class="kpi-value" :style="{ color: onlineRate >= 80 ? 'var(--green)' : 'var(--amber)' }">{{ onlineRate }}%</div>
        <div class="kpi-sub">Redis TTL 心跳判定</div>
      </div>
      <div class="card kpi">
        <div class="kpi-label">活动告警</div>
        <div class="kpi-value" :style="{ color: (kpi.activeAlarms || 0) > 0 ? 'var(--red)' : 'var(--green)' }">{{ kpi.activeAlarms ?? '-' }}</div>
        <div class="kpi-sub">严重 {{ kpi.criticalAlarms ?? 0 }} · 需人工处理</div>
      </div>
      <div class="card kpi">
        <div class="kpi-label">MQTT 接入</div>
        <div class="kpi-value" :style="{ color: kpi.mqttConnected ? 'var(--green)' : 'var(--red)' }">{{ kpi.mqttConnected ? '已连接' : '断开' }}</div>
        <div class="kpi-sub">实时事件 {{ realtime.eventCount }} 条</div>
      </div>
      <div class="card kpi">
        <div class="kpi-label">活跃 SIM 卡</div>
        <div class="kpi-value">{{ kpi.activeSims ?? '-' }} <span class="small muted">/ {{ kpi.totalSims ?? '-' }}</span></div>
        <div class="kpi-sub">耗尽 {{ kpi.exhaustedSims ?? 0 }} 张</div>
      </div>
      <div class="card kpi">
        <div class="kpi-label">蜂窝流量消耗</div>
        <div class="kpi-value">{{ kpi.totalDataUsedMb ?? 0 }} <span class="small muted">MB</span></div>
        <div class="kpi-sub">配额 {{ kpi.totalDataLimitMb ?? 0 }} MB</div>
      </div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head">
          <div class="card-title">实时遥测曲线 · {{ selectedDevice }} / {{ selectedMetric }}</div>
          <div class="flex">
            <select v-model="selectedDevice" class="select" style="width:155px">
              <option v-for="d in devices" :key="d.deviceId" :value="d.deviceId">{{ d.deviceId }}</option>
            </select>
            <select v-model="selectedMetric" class="select" style="width:135px">
              <option v-for="m in metrics" :key="m" :value="m">{{ m }}</option>
            </select>
          </div>
        </div>
        <div class="card-body"><ChartBox :option="liveOption" /></div>
      </div>
      <div class="card">
        <div class="card-head"><div class="card-title">最近告警</div><router-link class="small" to="/alarms">查看全部 →</router-link></div>
        <div class="card-body" style="padding:8px 14px">
          <div v-if="!kpi.recentAlarms?.length" class="empty">暂无告警事件</div>
          <table v-else>
            <thead><tr><th>设备</th><th>级别</th><th>指标</th><th>状态</th></tr></thead>
            <tbody>
              <tr v-for="a in kpi.recentAlarms.slice(0, 7)" :key="a.id">
                <td class="mono">{{ a.deviceId }}</td>
                <td><StatusBadge :value="a.severity" /></td>
                <td class="small">{{ a.metric }}</td>
                <td><StatusBadge :value="a.status" /></td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head">
        <div class="card-title">近 24 小时指标聚合（均值 / 峰值）</div>
        <router-link class="small" to="/telemetry">遥测探索 →</router-link>
      </div>
      <div class="card-body"><ChartBox :option="aggregateOption" compact /></div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { api } from '../api/client'
import { realtime, onRealtimeEvent } from '../api/realtime'
import ChartBox from '../components/ChartBox.vue'
import StatusBadge from '../components/StatusBadge.vue'

const kpi = ref({})
const devices = ref([])
const selectedDevice = ref('')
const selectedMetric = ref('temperature')
const metrics = ['temperature', 'humidity', 'voltage', 'latency_ms', 'packet_loss', 'throughput_mbps', 'battery_pct']
const series = ref([])
let unsubscribe = null
let refreshTimer = null

const onlineRate = computed(() => {
  const total = kpi.value.totalDevices || 0
  return total ? Math.round((kpi.value.onlineDevices || 0) * 100 / total) : 0
})

const liveOption = computed(() => ({
  backgroundColor: 'transparent',
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 18, top: 20, bottom: 32 },
  xAxis: { type: 'category', data: series.value.map((s) => s.t), axisLabel: { color: '#8ea3c2', fontSize: 11 } },
  yAxis: { type: 'value', scale: true, splitLine: { lineStyle: { color: '#1e2b44' } }, axisLabel: { color: '#8ea3c2', fontSize: 11 } },
  series: [{
    type: 'line', smooth: true, showSymbol: false, data: series.value.map((s) => s.v),
    lineStyle: { color: '#38bdf8', width: 2 },
    areaStyle: { color: 'rgba(56,189,248,0.14)' }
  }]
}))

const aggregateOption = computed(() => {
  const rows = kpi.value.metrics24h || []
  return {
    backgroundColor: 'transparent',
    tooltip: { trigger: 'axis' },
    legend: { data: ['平均值', '最大值'], textStyle: { color: '#8ea3c2' }, top: 0 },
    grid: { left: 50, right: 20, top: 34, bottom: 48 },
    xAxis: { type: 'category', data: rows.map((r) => r.metric), axisLabel: { color: '#8ea3c2', rotate: 25, fontSize: 11 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#1e2b44' } }, axisLabel: { color: '#8ea3c2', fontSize: 11 } },
    series: [
      { name: '平均值', type: 'bar', data: rows.map((r) => r.avgValue), itemStyle: { color: '#38bdf8', borderRadius: [4, 4, 0, 0] } },
      { name: '最大值', type: 'bar', data: rows.map((r) => r.maxValue), itemStyle: { color: '#a78bfa', borderRadius: [4, 4, 0, 0] } }
    ]
  }
})

async function load() {
  try {
    const [overview, dev] = await Promise.all([api.overview(), api.devices()])
    kpi.value = overview.data
    devices.value = dev.data
    if (!selectedDevice.value && devices.value.length) selectedDevice.value = devices.value[0].deviceId
  } catch (e) {
    console.error(e)
  }
}

function pushTelemetry(evt) {
  const p = evt.payload || {}
  if (p.deviceId !== selectedDevice.value) return
  const v = p.metrics?.[selectedMetric.value]
  if (v == null) return
  series.value.push({ t: new Date().toLocaleTimeString('zh-CN', { hour12: false }), v })
  if (series.value.length > 40) series.value.shift()
}

onMounted(async () => {
  await load()
  unsubscribe = onRealtimeEvent((evt) => {
    if (evt.type === 'telemetry') pushTelemetry(evt)
    if (['alarm', 'device', 'command'].includes(evt.type)) load()
  })
  refreshTimer = setInterval(load, 20000)
})
onBeforeUnmount(() => {
  unsubscribe?.()
  clearInterval(refreshTimer)
})
watch([selectedDevice, selectedMetric], () => { series.value = [] })
</script>
