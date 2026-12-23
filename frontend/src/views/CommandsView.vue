<template>
  <div>
    <div class="toolbar">
      <div>
        <div style="font-size:19px;font-weight:700">下行指令中心</div>
        <div class="small muted">通过 QoS 1 MQTT 向设备下发指令并跟踪 ACK 回执</div>
      </div>
      <div class="spacer" />
      <button class="btn" @click="load">刷新</button>
      <button class="btn btn-primary" @click="showSend = true">+ 下发指令</button>
    </div>

    <div class="card">
      <div class="card-body" style="padding-bottom:0">
        <div class="toolbar" style="margin-bottom:0">
          <select v-model="deviceFilter" class="select" @change="load">
            <option value="">全部设备</option>
            <option v-for="d in devices" :key="d.deviceId" :value="d.deviceId">{{ d.deviceId }}</option>
          </select>
          <span class="small muted">共 {{ commands.length }} 条指令</span>
        </div>
      </div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>指令 ID</th><th>设备</th><th>类型</th><th>状态</th><th>下发人</th><th>下发时间</th><th>确认时间</th><th>设备回执</th></tr></thead>
          <tbody>
            <tr v-if="!commands.length"><td colspan="8" class="empty">暂无指令记录</td></tr>
            <tr v-for="c in commands" :key="c.commandId">
              <td class="mono small">{{ c.commandId }}</td>
              <td class="mono" style="color:var(--accent)">{{ c.deviceId }}</td>
              <td><StatusBadge :value="c.commandType" :label="c.commandType" /></td>
              <td><StatusBadge :value="c.status" /></td>
              <td class="small">{{ c.issuedBy }}</td>
              <td class="small muted">{{ c.issuedAt }}</td>
              <td class="small muted">{{ c.acknowledgedAt || '-' }}</td>
              <td class="mono small muted">{{ c.resultJson ? c.resultJson.slice(0, 90) : '-' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <ModalDialog v-if="showSend" title="下发 MQTT 指令" @close="showSend = false">
      <div class="field"><label>目标设备 *</label>
        <select v-model="form.deviceId" class="select">
          <option v-for="d in devices" :key="d.deviceId" :value="d.deviceId">{{ d.deviceId }} · {{ d.name }}</option>
        </select>
      </div>
      <div class="field"><label>指令类型 *</label>
        <select v-model="form.commandType" class="select">
          <option v-for="t in ['POLL','REBOOT','RECONFIGURE','FIRMWARE_UPDATE','SET_PARAM']" :key="t">{{ t }}</option>
        </select>
      </div>
      <div class="field"><label>指令参数（JSON）</label><textarea v-model="form.payload" class="textarea" /></div>
      <div class="small muted" style="margin-bottom:10px">内置设备模拟器会在约 250ms 后自动回 ACK，可观察状态从 SENT → ACKED。</div>
      <template #footer>
        <button class="btn btn-primary" @click="send">发送指令</button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, reactive, ref } from 'vue'
import { api, toast } from '../api/client'
import { onRealtimeEvent } from '../api/realtime'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'

const devices = ref([])
const commands = ref([])
const deviceFilter = ref('')
const showSend = ref(false)
const form = reactive({ deviceId: '', commandType: 'POLL', payload: '{"source":"web-console"}' })
let unsubscribe = null

async function load() {
  try {
    const [dev, cmd] = await Promise.all([
      api.devices(),
      api.commands(deviceFilter.value || undefined)
    ])
    devices.value = dev.data
    commands.value = cmd.data
    if (!form.deviceId && devices.value.length) form.deviceId = devices.value[0].deviceId
  } catch (e) { toast(e.message, 'error') }
}

async function send() {
  try {
    const payload = JSON.parse(form.payload || '{}')
    const res = await api.sendCommand({ deviceId: form.deviceId, commandType: form.commandType, payload })
    toast(`指令已下发：${res.data.commandId}`)
    showSend.value = false
    load()
  } catch (e) { toast(e.message, 'error') }
}

onMounted(() => {
  load()
  unsubscribe = onRealtimeEvent((evt) => { if (evt.type === 'command') load() })
})
onBeforeUnmount(() => unsubscribe?.())
</script>
