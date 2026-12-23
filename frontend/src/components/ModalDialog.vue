<template>
  <div class="modal-mask" @click.self="$emit('close')">
    <div class="modal">
      <div class="modal-head">
        <div class="card-title">{{ title }}</div>
        <button class="close-x" @click="$emit('close')">×</button>
      </div>
      <div class="modal-body"><slot /></div>
      <div class="modal-foot">
        <button class="btn" @click="$emit('close')">{{ cancelText }}</button>
        <slot name="footer" />
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({ title: String, cancelText: { type: String, default: '取消' } })
defineEmits(['close'])
</script>
