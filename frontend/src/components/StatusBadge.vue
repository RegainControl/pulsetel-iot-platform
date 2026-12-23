<template>
  <span class="badge" :class="cls">{{ label }}</span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({ value: String, label: String })

const map = {
  ONLINE: ['badge-green', '在线'], ACTIVE: ['badge-green', '启用'],
  ACKED: ['badge-green', '已确认'], RESOLVED: ['badge-green', '已解决'],
  GOOD: ['badge-green', '正常'],
  OFFLINE: ['badge-gray', '离线'], SENT: ['badge-blue', '已下发'],
  PENDING: ['badge-gray', '待下发'], INFO: ['badge-blue', '信息'],
  WARNING: ['badge-amber', '警告'], MINOR: ['badge-amber', '次要'],
  ACKNOWLEDGED: ['badge-blue', '已确认'], MAINTENANCE: ['badge-purple', '维护'],
  SUSPENDED: ['badge-amber', '暂停'], UNCERTAIN: ['badge-amber', '不确定'],
  CRITICAL: ['badge-red', '严重'], MAJOR: ['badge-red', '主要'],
  FAULT: ['badge-red', '故障'], EXHAUSTED: ['badge-red', '流量耗尽'],
  FAILED: ['badge-red', '失败'], TIMEOUT: ['badge-red', '超时'], BAD: ['badge-red', '异常']
}

const cls = computed(() => (map[props.value] || ['badge-gray', props.value || '-'])[0])
const label = computed(() => props.label || (map[props.value] || ['badge-gray', props.value || '-'])[1])
</script>
