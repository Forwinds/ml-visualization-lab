<script setup lang="ts">
import { nextTick, onMounted, ref, watch } from 'vue'
import { authenticate, checkSession, loginDialog, logout, sessionError, username } from '../api/session'

const dialog = ref<HTMLDialogElement | null>(null)
const name = ref('')
const password = ref('')
const busy = ref(false)
const error = ref('')
onMounted(() => void checkSession())

watch(loginDialog, async mode => {
  error.value = ''
  password.value = ''
  if (!mode) return dialog.value?.close()
  await nextTick()
  if (!dialog.value?.open) dialog.value?.showModal()
})

async function submit() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    if (username.value) await logout()
    else await authenticate(name.value, password.value, loginDialog.value === 'register')
  } catch (failure) {
    error.value = failure instanceof Error ? failure.message : '请稍后重试。'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="account-menu">
    <template v-if="username">
      <a class="profile-link" href="#profile" :title="username"><strong>{{ username }}</strong>个人中心</a>
      <button type="button" :disabled="busy" @click="submit">退出登录</button>
    </template>
    <template v-else>
      <button type="button" @click="loginDialog = 'login'">登录</button>
      <button type="button" @click="loginDialog = 'register'">注册</button>
    </template>
    <p v-if="sessionError || (error && !loginDialog)" role="alert">{{ sessionError || error }}</p>
  </div>
  <dialog ref="dialog" aria-labelledby="auth-heading" @cancel.prevent="!busy && (loginDialog = null)">
    <form v-if="loginDialog" class="account-form" @submit.prevent="submit">
      <h2 id="auth-heading">{{ loginDialog === 'register' ? '注册账号' : '登录实验台' }}</h2>
      <p>登录后可将当前进度保存到「我的实验」，仅本人可见。</p>
      <label>用户名<input v-model.trim="name" required autofocus autocomplete="username" maxlength="32" pattern="[A-Za-z0-9_]{3,32}" /></label>
      <small>3–32 位英文字母、数字或下划线，大小写通用。</small>
      <label>密码<input v-model="password" required type="password" :autocomplete="loginDialog === 'register' ? 'new-password' : 'current-password'" minlength="12" maxlength="64" /></label>
      <small>12–64 个字符，UTF-8 编码最多 72 字节。</small>
      <p v-if="error" class="error-text" role="alert">{{ error }}</p>
      <button type="submit" :disabled="busy">{{ loginDialog === 'register' ? '注册并登录' : '登录' }}</button>
      <div class="secondary-actions">
        <button class="secondary" type="button" :disabled="busy" @click="loginDialog = loginDialog === 'login' ? 'register' : 'login'">{{ loginDialog === 'login' ? '注册账号' : '已有账号' }}</button>
        <button class="secondary" type="button" :disabled="busy" @click="loginDialog = null">取消</button>
      </div>
    </form>
  </dialog>
</template>

<style scoped>
.account-menu { display: flex; align-items: center; gap: 10px; color: white; }
.account-menu button, .profile-link { flex: none; width: auto; margin: 0; border-radius: 30px; padding: 9px 18px; background: #122e552e; color: white; border: 1px solid #ffffff90; font-size: 14px; font-weight: 600; text-decoration: none; }
.account-menu button:last-of-type:not(:hover) { background: white; color: #132d46; border-color: white; }
.account-menu button:hover, .profile-link:hover { color: #123452; background: #ccfff5; }
.profile-link { display: flex; gap: 10px; align-items: center; }
.profile-link strong { max-width: 12ch; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-weight: 500; }
.account-menu p { position: absolute; right: 12px; top: 90%; color: var(--ink); background: white; padding: 8px; border-radius: 8px; }
@media(max-width: 650px) {
  .profile-link strong { display: none; }
  .account-menu { gap: 5px; }
  .account-menu button, .profile-link { padding: 8px 10px; font-size: 12px; }
}
dialog { padding: 0; width: min(380px, 92vw); border: 0; border-radius: 14px; color: var(--ink); }
dialog::backdrop { background: #0b241e80; }
.account-form { padding: 24px; }
.account-form h2 { margin: 0; }
.account-form p, .account-form small { font-size: 13px; line-height: 1.6; }
.account-form small { color: var(--muted); }
.account-form label { display: grid; gap: 6px; margin: 14px 0 4px; font-size: 14px; font-weight: 600; }
.account-form input { padding: 9px; min-width: 0; font: inherit; border: 1px solid #91ada5; border-radius: 6px; }
</style>
