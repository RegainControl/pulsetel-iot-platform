<template>
  <div>
    <div class="toolbar">
      <div>
        <div style="font-size:19px;font-weight:700">告警中心</div>
        <div class="small muted">阈值规则管理、分级告警事件、确认与解决闭环</div>
      </div>
      <div class="spacer" />
      <button class="btn" @click="load">刷新</button>
      <button v-if="tab === 'rules'" class="btn btn-primary" @click="showRule = true">+ 新建规则</button>
    </div>

    <div class="tabs">
      <button class="tab" :class="{ active: tab === 'events' }" @click="tab = 'events'">告警事件 ({{ events.length }})</button>
      <button class="tab" :class="{ active: tab === 'rules' }" @click="tab = 'rules'">告警规则 ({{ rules.length }})</button>
    </div>

    <div v-if="tab === 'events'" class="card">
      <div class="card-body" style="padding-bottom:0">
        <div class="toolbar" style="margin-bottom:0">
          <select v-model="statusFilter" class="select" @change="load">
            <option value="">全部状态</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="ACKNOWLEDGED">ACKNOWLEDGED</option>
            <option value="RESOLVED">RESOLVED</option>
          </select>
          <span class="small muted">共 {{ events.length }} 条</span>
        </div>
      </div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>ID</th><th>设备</th><th>级别</th><th>指标</th><th>观测值 / 阈值</th><th>规则</th><th>状态</th><th>触发时间</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-if="!events.length"><td colspan="9" class="empty">暂无告警事件</td></tr>
            <tr v-for="e in events" :key="e.id">
              <td class="mono">#{{ e.id }}</td>
              <td class="mono" style="color:var(--accent)">{{ e.deviceId }}</td>
              <td><StatusBadge :value="e.severity" /></td>
              <td class="mono">{{ e.metric }}</td>
              <td class="small">{{ e.observedValue }} / {{ e.threshold }}</td>
              <td class="small">{{ e.ruleName }}</td>
              <td><StatusBadge :value="e.status" /></td>
              <td class="small muted">{{ e.triggeredAt }}</td>
              <td>
                <div class="actions">
                  <button v-if="e.status === 'ACTIVE'" class="btn btn-sm" @click="ack(e)">确认</button>
                  <button v-if="e.status !== 'RESOLVED'" class="btn btn-sm" @click="resolve(e)">解决</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-else class="card">
      <div class="table-wrap">
        <table>
          <thead><tr><th>ID</th><th>规则名称</th><th>设备类型</th><th>指标</th><th>条件</th><th>级别</th><th>冷却(秒)</th><th>启用</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-if="!rules.length"><td colspan="9" class="empty">暂无规则</td></tr>
            <tr v-for="r in rules" :key="r.id">
              <td class="mono">#{{ r.id }}</td>
              <td style="font-weight:600">{{ r.name }}</td>
              <td class="small">{{ r.deviceType || 'ALL' }}</td>
              <td class="mono">{{ r.metric }}</td>
              <td class="small">{{ r.operator }} {{ r.threshold }}</td>
              <td><StatusBadge :value="r.severity" /></td>
              <td class="small">{{ r.cooldownSeconds }}</td>
              <td><StatusBadge :value="r.enabled ? 'ACTIVE' : 'OFFLINE'" :label="r.enabled ? '启用' : '停用'" /></td>
              <td>
                <div class="actions">
                  <button class="btn btn-sm" @click="toggle(r)">{{ r.enabled ? '停用' : '启用' }}</button>
                  <button class="btn btn-sm btn-danger" @click="removeRule(r)">删除</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <ModalDialog v-if="showRule" title="新建阈值告警规则" @close="showRule = false">
      <div class="field"><label>规则名称 *</label><input v-model="rule.name" class="input" placeholder="高温告警" /></div>
      <div class="field-row">
        <div class="field"><label>设备类型</label>
          <select v-model="rule.deviceType" class="select"><option value="">ALL</option><option v-for="t in ['GATEWAY','RTU','CPE','SENSOR','ROUTER','METER']" :key="t">{{ t }}</option></select>
        </div>
        <div class="field"><label>指标 *</label><input v-model="rule.metric" class="input" placeholder="temperature" /></div>
      </div>
      <div class="field-row">
        <div class="field"><label>比较符 *</label>
          <select v-model="rule.operator" class="select"><option v-for="o in ['GT','GTE','LT','LTE','EQ']" :key="o">{{ o }}</option></select>
        </div>
        <div class="field"><label>阈值 *</label><input v-model.number="rule.threshold" type="number" step="0.1" class="input" /></div>
      </div>
      <div class="field-row">
        <div class="field"><label>级别 *</label>
          <select v-model="rule.severity" class="select"><option v-for="s in ['CRITICAL','MAJOR','MINOR','WARNING']" :key="s">{{ s }}</option></select>
        </div>
        <div class="field"><label>冷却时间（秒）</label><input v-model.number="rule.cooldownSeconds" type="number" class="input" /></div>
      </div>
      <div class="field"><label>描述</label><input v-model="rule.description" class="input" placeholder="可选" /></div>
      <template #footer>
        <button class="btn btn-primary" @click="createRule">创建规则</button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { api, toast } from '../api/client'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'

const tab = ref('events')
const statusFilter = ref('')
const events = ref([])
const rules = ref([])
const showRule = ref(false)
const rule = reactive({ name: '', deviceType: '', metric: 'temperature', operator: 'GT', threshold: 70, severity: 'CRITICAL', cooldownSeconds: 300, description: '' })

async function load() {
  try {
    const [ev, ru] = await Promise.all([api.alarms(statusFilter.value || undefined), api.rules()])
    events.value = ev.data
    rules.value = ru.data
  } catch (e) { toast(e.message, 'error') }
}

async function ack(e) {
  try { await api.ackAlarm(e.id); toast('告警已确认'); load() }
  catch (err) { toast(err.message, 'error') }
}
async function resolve(e) {
  try { await api.resolveAlarm(e.id); toast('告警已解决'); load() }
  catch (err) { toast(err.message, 'error') }
}
async function toggle(r) {
  try { await api.toggleRule(r.id, !r.enabled); toast('规则状态已更新'); load() }
  catch (err) { toast(err.message, 'error') }
}
async function removeRule(r) {
  if (!confirm(`确认删除规则「${r.name}」？`)) return
  try { await api.deleteRule(r.id); toast('规则已删除'); load() }
  catch (err) { toast(err.message, 'error') }
}
async function createRule() {
  try {
    await api.createRule({ ...rule, deviceType: rule.deviceType || null })
    toast('规则创建成功')
    showRule.value = false
    load()
  } catch (e) { toast(e.message, 'error') }
}

onMounted(load)
</script>
