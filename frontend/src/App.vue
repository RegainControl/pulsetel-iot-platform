<template>
  <router-view />
  <div class="toast-stack">
    <div v-for="t in toasts" :key="t.id" class="toast" :class="`toast-${t.type}`">
      <span class="toast-dot" />
      <span>{{ t.message }}</span>
    </div>
  </div>
</template>

<script setup>
import { toasts } from './api/client'
</script>
