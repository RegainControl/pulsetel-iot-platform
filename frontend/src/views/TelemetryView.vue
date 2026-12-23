<template>
  <div>
    <div class="toolbar">
      <div>
        <div style="font-size:19px;font-weight:700">遥测数据探索</div>
        <div class="small muted">查询 MySQL 时序历史、Redis 最新值缓存，或直接注入模拟遥测</div>
      </div>
      <div class="spacer" />
      <button class="btn" @click="load">查询</button>
      <button class="btn btn-primary" @click="showInject = true">+ 注入测试遥测</button>
    </div>

    <div class="card" style="margin-bottom:16px">
      <div class="card-body">
        <div class="toolbar" style="margin-bottom:0">
          <select v-model="deviceId" class="select" style="min-width:190px">
            <option v-for="d in devices" :key="d.deviceId" :value="d.deviceId">{{ d.deviceId }} · {{ d.name }}</option>
          </select>
          <select v-model="metric" class="select" style="min-width:160px">
            <option value="">全部指标</option>
            <option v-for="m in metrics" :key="m" :value="m">{{ m }}</option>
          </select>
          <select v-model.number="hours" class="select" style="min-width:120px" @change="load">
            <option :value="1">近 1 小时</option>
            <option :value="6">近 6 小时</option>
            <option :value="24">近 24 小时</option>
            <option :value="72">近 72 小时</option>
          </select>
          <span class="small muted">{{ history.length }} 条记录</span>
        </div>
      </div>
    </div>

    <div class="grid-even">
      <div class="card">
        <div class="card-head"><div class="card-title">时序曲线</div><span class="small muted">{{ metric || '全部指标（按指标分组）' }}</span></div>
        <div class="card-body"><ChartBox :option="chartOption" /></div>
      </div>
      <div class="card">
        <div class="card-head"><div class="card-title">Redis 最新值缓存</div><button class="btn btn-sm" @click="loadLatest">刷新</button></div>
        <div class="card-body" style="padding:8px 14px">
          <div v-if="!Object.keys(latest).length" class="empty">暂无缓存数据</div>
          <table v-else>
            <thead><tr><th>指标</th><th>数值</th><th>单位</th><th>时间戳</th></tr></thead>
            <tbody>
              <tr v-for="(v, k) in latest" :key="k">
                <td class="mono">{{ k }}</td>
                <td style="font-weight:650">{{ v.value }}</td>
                <td class="small muted">{{ v.unit }}</td>
                <td class="small muted">{{ v.ts }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><div class="card-title">历史明细（最近 100 条）</div></div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>时间</th><th>指标</th><th>数值</th><th>单位</th><th>质量</th><th>入库时间</th></tr></thead>
          <tbody>
            <tr v-if="!history.length"><td colspan="6" class="empty">所选时间范围无记录</td></tr>
            <tr v-for="r in history.slice(-100).reverse()" :key="r.id">
              <td class="mono small">{{ r.recordedAt }}</td>
              <td class="mono">{{ r.metric }}</td>
              <td style="font-weight:650">{{ r.metricValue }}</td>
              <td class="small muted">{{ r.unit || '-' }}</td>
              <td><StatusBadge :value="r.quality" /></td>
              <td class="mono small muted">{{ r.receivedAt }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <ModalDialog v-if="showInject" title="注入测试遥测" @close="showInject = false">
      <div class="small muted" style="margin-bottom:14px">通过 REST 调用与 MQTT 完全相同的接入管线，会触发 Redis 缓存、告警评估与 SSE 广播。</div>
      <div class="field"><label>目标设备</label>
        <select v-model="inject.deviceId" class="select">
          <option v-for="d in devices" :key="d.deviceId" :value="d.deviceId">{{ d.deviceId }}</option>
        </select>
      </div>
      <div class="field"><label>指标 JSON（可填 temperature 触发高温告警）</label>
        <textarea v-model="inject.metrics" class="textarea" />
      </div>
      <template #footer>
        <button class="btn btn-primary" @click="injectData">注入并观察实时推送</button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { api, toast } from '../api/client'
import ChartBox from '../components/ChartBox.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'

const devices = ref([])
const deviceId = ref('')
const metric = ref('temperature')
const hours = ref(24)
const history = ref([])
const latest = ref({})
const showInject = ref(false)
const inject = reactive({ deviceId: '', metrics: '{"temperature": 78.5, "humidity": 62}' })
const metrics = ['temperature', 'humidity', 'voltage', 'latency_ms', 'packet_loss', 'throughput_mbps', 'battery_pct']

const chartOption = computed(() => {
  const rows = history.value
  const keys = metric.value ? [metric.value] : [...new Set(rows.map((r) => r.metric))]
  const times = [...new Set(rows.map((r) => r.recordedAt))]
  const palette = ['#38bdf8', '#34d399', '#fbbf24', '#f87171', '#a78bfa', '#fb923c', '#22d3ee']
  return {
    backgroundColor: 'transparent',
    tooltip: { trigger: 'axis' },
    legend: { data: keys, textStyle: { color: '#8ea3c2' }, top: 0 },
    grid: { left: 50, right: 20, top: 36, bottom: 42 },
    xAxis: { type: 'category', data: times.map((t) => String(t).slice(11, 19)), axisLabel: { color: '#8ea3c2', fontSize: 10 } },
    yAxis: { type: 'value', scale: true, splitLine: { lineStyle: { color: '#1e2b44' } }, axisLabel: { color: '#8ea3c2', fontSize: 11 } },
    series: keys.map((k, i) => ({
      name: k, type: 'line', showSymbol: false, smooth: true,
      data: times.map((t) => rows.find((r) => r.recordedAt === t && r.metric === k)?.metricValue ?? null),
      lineStyle: { color: palette[i % palette.length], width: 2 }
    }))
  }
})

async function loadLatest() {
  if (!deviceId.value) return
  try { latest.value = (await api.latest(deviceId.value)).data }
  catch (e) { toast(e.message, 'error') }
}

async function load() {
  if (!deviceId.value) return
  try {
    const res = await api.history(deviceId.value, { metric: metric.value || undefined, hours: hours.value, limit: 500 })
    history.value = res.data
    await loadLatest()
  } catch (e) { toast(e.message, 'error') }
}

async function injectData() {
  try {
    const metrics = JSON.parse(inject.metrics)
    await api.ingest(inject.deviceId, { metrics })
    toast('遥测已注入，实时看板与告警引擎已同步')
    showInject.value = false
    await load()
  } catch (e) { toast(e.message, 'error') }
}

onMounted(async () => {
  try {
    devices.value = (await api.devices()).data
    deviceId.value = devices.value[0]?.deviceId || ''
    inject.deviceId = deviceId.value
    await load()
  } catch (e) { toast(e.message, 'error') }
})
watch(deviceId, () => { inject.deviceId = deviceId.value; load() })
</script>
