<script setup lang="ts">
import { loginDialog, username } from '../api/session'

const scope = defineModel<'public' | 'mine'>({ required: true })
defineProps<{ disabled: boolean }>()
</script>

<template>
  <div class="history-scope" role="group" aria-label="实验范围">
    <button type="button" class="secondary" :disabled="disabled" :aria-pressed="scope === 'public'" @click="scope = 'public'">公开区</button>
    <button type="button" class="secondary" :disabled="disabled" :aria-pressed="scope === 'mine'" @click="username ? scope = 'mine' : loginDialog = 'login'">我的实验</button>
  </div>
  <p class="status-note">{{ scope === 'public' ? '公开实验只读。打开后可以继续运行，登录后可保存个人副本。' : '仅你可以查看和恢复这里的实验。' }}</p>
</template>

<style scoped>
.history-scope { display:flex; gap:8px; margin-top:14px; }
.history-scope button { width: auto; margin:0; padding:7px 16px; }
.history-scope button[aria-pressed=true] { background:var(--soft-accent); color:var(--accent); border-color:var(--accent); }
</style>
