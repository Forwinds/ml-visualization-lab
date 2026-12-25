import { ref } from 'vue'

export const username = ref<string | null>(null)
export const sessionReady = ref(false)
export const loginDialog = ref<'login' | 'register' | null>(null)
export const sessionError = ref('')
const changes = typeof BroadcastChannel === 'function' ? new BroadcastChannel('ml-lab-auth') : null
let csrfToken = ''
let checking: Promise<void> | undefined

export function checkSession() {
  if (checking) return checking
  checking = fetch('/api/auth/session', { cache: 'no-store', signal: AbortSignal.timeout(10000) })
    .then(async response => {
      if (!response.ok) throw new Error('无法读取登录状态。')
      const session: { username: string | null; csrfToken: string } = await response.json()
      if (username.value && username.value !== session.username) {
        location.reload()
        return
      }
      csrfToken = session.csrfToken
      username.value = session.username
      sessionReady.value = true
      sessionError.value = ''
    })
    .catch(() => { sessionError.value = '无法读取登录状态，请重试。' })
    .finally(() => { checking = undefined })
  return checking
}

export function allowSave() {
  if (username.value) return true
  loginDialog.value = 'login'
  return false
}

export function csrfHeaders() {
  return { 'X-CSRF-TOKEN': csrfToken }
}

async function submit(path: string, body?: BodyInit) {
  const response = await fetch('/api/auth/' + path, {
    method: 'POST', body, signal: AbortSignal.timeout(12000),
    headers: path === 'register' ? { ...csrfHeaders(), 'Content-Type': 'application/json' } : csrfHeaders(),
  })
  if (response.status === 429) throw new Error('操作频繁，请稍后再试。')
  if (response.status === 409) throw new Error('用户名已被使用，请更换用户名。')
  if (response.status === 401) throw new Error('用户名或密码错误。')
  if (response.status === 403) {
    await checkSession()
    throw new Error('登录状态已更新，请重试。')
  }
  if (response.status === 400) throw new Error('请检查用户名和密码格式。')
  if (!response.ok) throw new Error('账号服务暂时不可用。')
}

export async function authenticate(name: string, password: string, register: boolean) {
  if (!sessionReady.value) await checkSession()
  if (!sessionReady.value) throw new Error('请检查后端服务。')
  const credentials = { username: name.trim(), password }
  if (register) await submit('register', JSON.stringify(credentials))
  await submit('login', new URLSearchParams(credentials))
  await checkSession()
  if (!username.value) throw new Error('请重新登录。')
  loginDialog.value = null
  changes?.postMessage('updated')
}

export async function logout() {
  await submit('logout')
  changes?.postMessage('updated')
  location.reload()
}

changes?.addEventListener('message', () => {
  if (username.value) location.reload()
  else void checkSession()
})
window.addEventListener('pageshow', event => { if (event.persisted) location.reload() })
window.addEventListener('focus', () => { if (username.value) void checkSession() })
