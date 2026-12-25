import { onActivated, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import { labAnchor } from '../algorithms'
import { username } from './session'

type Scope = 'public' | 'mine'

interface CanvasState {
  busy: () => boolean
  dirty: () => boolean
  forget: (id: number) => void
}
const canvases = new Map<string, CanvasState>()
let pending: { algorithm: string; id: number } | null = null

export function editPersonal(algorithm: string, id: number) {
  const canvas = canvases.get(algorithm)
  if (canvas?.busy()) {
    window.alert('该算法正在运行，请等当前操作完成。')
    return
  }
  if (canvas?.dirty() && !window.confirm('该算法的画布有未保存的进度。打开实验将覆盖这些内容，确定继续吗？')) return
  pending = { algorithm, id }
  location.hash = labAnchor(algorithm)
}

export function forgetPersonal(algorithm: string, id: number) {
  canvases.get(algorithm)?.forget(id)
}

export function useExperimentHistory<T>(list: (scope: Scope) => Promise<T[]>) {
  const historyScope = ref<Scope>(username.value ? 'mine' : 'public')
  const history = shallowRef<T[]>([])
  const historyLoading = ref(false)
  const historyError = ref('')
  const savedId = ref<number | null>(null)
  const editId = ref<number | null>(null)
  const publicSource = ref<number | null>(null)
  let requestNumber = 0

  async function refreshHistory() {
    const request = ++requestNumber
    historyLoading.value = true
    historyError.value = ''
    try {
      const records = await list(historyScope.value)
      if (request === requestNumber) history.value = records
    } catch (error) {
      if (request === requestNumber) historyError.value = error instanceof Error ? error.message : '读取实验历史失败。'
    } finally {
      if (request === requestNumber) historyLoading.value = false
    }
  }

  function markSaved(id: number) {
    if (editId.value !== id) editId.value = null
    savedId.value = id
    publicSource.value = null
    if (historyScope.value === 'mine') void refreshHistory()
    else historyScope.value = 'mine'
  }

  function markOpened(id: number, source: Scope, editing: boolean) {
    editId.value = editing && source === 'mine' ? id : null
    publicSource.value = source === 'public' ? id : null
    savedId.value = source === 'mine' ? id : null
  }

  function connectCanvas(algorithm: string, busy: () => boolean, hasInput: () => boolean,
                         open: (id: number, editing: boolean) => Promise<void>) {
    const dirty = () => hasInput() && savedId.value === null && publicSource.value === null
    canvases.set(algorithm, {
      busy, dirty,
      forget(id) {
        if (savedId.value === id) savedId.value = null
        if (editId.value === id) editId.value = null
        if (historyScope.value === 'mine') void refreshHistory()
      },
    })
    onUnmounted(() => canvases.delete(algorithm))
    onActivated(() => {
      if (pending?.algorithm !== algorithm) return
      const { id } = pending
      pending = null
      historyScope.value = 'mine'
      void open(id, true)
    })
    return () => !dirty() || window.confirm('打开此实验会覆盖画布上未保存的进度，确定继续吗？')
  }

  watch(username, user => { historyScope.value = user ? 'mine' : 'public' })
  watch(historyScope, () => {
    history.value = []
    void refreshHistory()
  })
  onMounted(() => void refreshHistory())

  return { historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas }
}
