<template>
  <div>
    <div class="toolbar">
      <div>
        <div style="font-size:19px;font-weight:700">设备台账</div>
        <div class="small muted">管理网关、RTU、CPE、传感器与电表，查看 Redis 心跳与最新遥测</div>
      </div>
      <div class="spacer" />
      <button class="btn" @click="load">刷新</button>
      <button class="btn btn-primary" @click="showCreate = true">+ 注册设备</button>
    </div>

    <div class="card">
      <div class="card-body" style="padding-bottom:0">
        <div class="toolbar">
          <input v-model="q" class="input" placeholder="搜索设备 ID / 名称 / IP" />
          <select v-model="statusFilter" class="select" @change="load">
            <option value="">全部状态</option>
            <option v-for="s in ['ONLINE','OFFLINE','MAINTENANCE','FAULT']" :key="s" :value="s">{{ s }}</option>
          </select>
          <select v-model="typeFilter" class="select" @change="load">
            <option value="">全部类型</option>
            <option v-for="t in ['GATEWAY','RTU','CPE','SENSOR','ROUTER','METER']" :key="t" :value="t">{{ t }}</option>
          </select>
          <span class="small muted">共 {{ filtered.length }} 台</span>
        </div>
      </div>
      <div class="table-wrap">
        <table>
          <thead>
            <tr><th>设备 ID</th><th>名称</th><th>类型</th><th>状态</th><th>Redis 心跳</th><th>信号 / 电量</th><th>IP 地址</th><th>最近上报</th><th>操作</th></tr>
          </thead>
          <tbody>
            <tr v-if="!filtered.length"><td colspan="9" class="empty">暂无匹配设备</td></tr>
            <tr v-for="d in filtered" :key="d.deviceId">
              <td class="mono" style="color:var(--accent);cursor:pointer" @click="openDetail(d.deviceId)">{{ d.deviceId }}</td>
              <td>{{ d.name }}</td>
              <td><StatusBadge :value="d.deviceType" :label="d.deviceType" /></td>
              <td><StatusBadge :value="d.status" /></td>
              <td><StatusBadge :value="d.redisOnline ? 'ONLINE' : 'OFFLINE'" :label="d.redisOnline ? '存活' : '过期'" /></td>
              <td class="small">{{ d.signalDbm ?? '-' }} dBm / {{ d.batteryPct != null ? d.batteryPct + '%' : '-' }}</td>
              <td class="mono small">{{ d.ipAddress || '-' }}</td>
              <td class="small muted">{{ fmt(d.lastSeen) }}</td>
              <td>
                <div class="actions">
                  <button class="btn btn-sm" @click="openDetail(d.deviceId)">详情</button>
                  <button class="btn btn-sm" @click="commandTo = d.deviceId">下发指令</button>
                  <button class="btn btn-sm btn-danger" @click="remove(d)">删除</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- Detail modal -->
    <ModalDialog v-if="detail" :title="`设备详情 · ${detail.device.deviceId}`" @close="detail = null">
      <div class="kpi-grid" style="grid-template-columns:1fr 1fr;margin-bottom:16px">
        <div class="card" style="padding:12px"><div class="small muted">名称 / 型号</div><div style="font-weight:600">{{ detail.device.name }} · {{ detail.device.model || '-' }}</div></div>
        <div class="card" style="padding:12px"><div class="small muted">固件 / 状态</div><div style="font-weight:600">{{ detail.device.firmwareVersion || '-' }} · {{ detail.device.status }}</div></div>
      </div>
      <div class="card-title" style="margin-bottom:10px">Redis 最新遥测缓存</div>
      <div v-if="!Object.keys(detail.latestTelemetry || {}).length" class="empty">暂无缓存遥测</div>
      <table v-else>
        <thead><tr><th>指标</th><th>数值</th><th>单位</th><th>时间</th></tr></thead>
        <tbody>
          <tr v-for="(val, key) in detail.latestTelemetry" :key="key">
            <td class="mono">{{ key }}</td>
            <td style="font-weight:650">{{ val.value }}</td>
            <td class="small muted">{{ val.unit }}</td>
            <td class="small muted">{{ val.ts }}</td>
          </tr>
        </tbody>
      </table>
      <template #footer>
        <button class="btn btn-primary" @click="commandTo = detail.device.deviceId; detail = null">下发指令</button>
        <button class="btn" @click="detail = null">关闭</button>
      </template>
    </ModalDialog>

    <!-- Create modal -->
    <ModalDialog v-if="showCreate" title="注册新设备" @close="showCreate = false">
      <div class="field-row">
        <div class="field"><label>设备 ID *</label><input v-model="form.deviceId" class="input" placeholder="GW-BJ-009" /></div>
        <div class="field"><label>设备名称 *</label><input v-model="form.name" class="input" placeholder="北京 9 号网关" /></div>
      </div>
      <div class="field-row">
        <div class="field"><label>设备类型 *</label>
          <select v-model="form.deviceType" class="select"><option v-for="t in ['GATEWAY','RTU','CPE','SENSOR','ROUTER','METER']" :key="t">{{ t }}</option></select>
        </div>
        <div class="field"><label>型号</label><input v-model="form.model" class="input" placeholder="PulseTel-GW-5G" /></div>
      </div>
      <div class="field-row">
        <div class="field"><label>固件版本</label><input v-model="form.firmwareVersion" class="input" placeholder="2.4.1" /></div>
        <div class="field"><label>IP 地址</label><input v-model="form.ipAddress" class="input" placeholder="192.0.2.18" /></div>
      </div>
      <div class="field-row">
        <div class="field"><label>站点 ID</label><input v-model.number="form.siteId" type="number" class="input" placeholder="可选" /></div>
        <div class="field"><label>SIM ID</label><input v-model.number="form.simId" type="number" class="input" placeholder="可选" /></div>
      </div>
      <template #footer>
        <button class="btn btn-primary" :disabled="saving" @click="create">{{ saving ? '提交中...' : '确认注册' }}</button>
      </template>
    </ModalDialog>

    <!-- Quick command modal -->
    <ModalDialog v-if="commandTo" :title="`向 ${commandTo} 下发指令`" @close="commandTo = ''">
      <div class="field"><label>指令类型</label>
        <select v-model="cmdForm.commandType" class="select">
          <option v-for="t in ['POLL','REBOOT','RECONFIGURE','FIRMWARE_UPDATE','SET_PARAM']" :key="t">{{ t }}</option>
        </select>
      </div>
      <div class="field"><label>参数（JSON）</label><textarea v-model="cmdForm.payload" class="textarea" /></div>
      <template #footer>
        <button class="btn btn-primary" @click="sendCommand">发送 MQTT 指令</button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api, toast } from '../api/client'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'

const rows = ref([])
const q = ref('')
const statusFilter = ref('')
const typeFilter = ref('')
const detail = ref(null)
const showCreate = ref(false)
const saving = ref(false)
const commandTo = ref('')
const cmdForm = reactive({ commandType: 'POLL', payload: '{"source":"web-console"}' })
const form = reactive({ deviceId: '', name: '', deviceType: 'GATEWAY', model: '', firmwareVersion: '', ipAddress: '', siteId: null, simId: null })

const filtered = computed(() => rows.value.filter((d) => {
  const kw = q.value.trim().toLowerCase()
  return (!kw || [d.deviceId, d.name, d.ipAddress].some((v) => (v || '').toLowerCase().includes(kw)))
}))

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }

async function load() {
  try {
    const res = await api.devices({ status: statusFilter.value || undefined, type: typeFilter.value || undefined })
    rows.value = res.data
  } catch (e) { toast(e.message, 'error') }
}

async function openDetail(deviceId) {
  try { detail.value = (await api.device(deviceId)).data }
  catch (e) { toast(e.message, 'error') }
}

async function create() {
  saving.value = true
  try {
    await api.createDevice({ ...form, siteId: form.siteId || null, simId: form.simId || null })
    toast('设备注册成功')
    showCreate.value = false
    load()
  } catch (e) { toast(e.message, 'error') }
  finally { saving.value = false }
}

async function remove(d) {
  if (!confirm(`确认删除设备 ${d.deviceId}？`)) return
  try { await api.deleteDevice(d.deviceId); toast('设备已删除'); load() }
  catch (e) { toast(e.message, 'error') }
}

async function sendCommand() {
  try {
    const payload = JSON.parse(cmdForm.payload || '{}')
    const res = await api.sendCommand({ deviceId: commandTo.value, commandType: cmdForm.commandType, payload })
    toast(`指令已下发：${res.data.commandId}`)
    commandTo.value = ''
  } catch (e) { toast(e.message, 'error') }
}

onMounted(load)
</script>
