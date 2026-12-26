import { computed, ref, shallowRef } from 'vue'
import { useExperimentHistory } from '../api/useExperimentHistory'
import { allowSave } from '../api/session'
import {
  getVisualExperiment, listVisualExperiments, saveVisualExperiment, stepVisualExperiment,
  type SamplePoint, type VisualAlgorithm, type VisualResults, type VisualRun, type VisualSnapshot,
} from '../api/experiments'
import { useAnimation } from './useAnimation'

interface ExperimentOptions {
  duration: number
  label?: () => number
  parameters?: () => Partial<Pick<VisualRun, 'penalty' | 'epsilon' | 'minPoints'>>
  restore?: (run: VisualRun) => void
  validate?: (samples: VisualRun['samples']) => string
}

export function useVisualExperiment<A extends VisualAlgorithm>(algorithm: A, options: ExperimentOptions) {
  const { progress, running, start, finish } = useAnimation(options.duration)
  const samples = ref<VisualRun['samples']>([])
  const snapshot = shallowRef<VisualSnapshot<A> | null>(null)
  const previous = shallowRef<VisualResults[A] | null>(null)
  const result = computed(() => snapshot.value?.result ?? null)
  const selected = ref<number | null>(null)
  const busy = ref(false)
  const error = ref('')
  const history = useExperimentHistory(scope => listVisualExperiments(algorithm, scope))
  const { historyScope, historyError, savedId, publicSource, editId, markSaved, markOpened, connectCanvas } = history
  const problem = computed(() => samples.value.length < 2
    ? '请先在画布上放置至少两个样本点。'
    : options.validate?.(samples.value) ?? '')

  function addPoint(point: SamplePoint) {
    if (busy.value || result.value || samples.value.length === 100) return
    samples.value.push({ point, label: options.label?.() ?? null })
  }

  function reset() {
    finish()
    previous.value = null
    snapshot.value = null
    selected.value = null
    publicSource.value = null
    savedId.value = null
    error.value = ''
  }

  async function advance() {
    if (busy.value || running.value || problem.value || result.value?.finished) return
    busy.value = true
    error.value = ''
    try {
      const request: VisualRun = { samples: samples.value, step: (result.value?.step ?? 0) + 1 }
      Object.assign(request, options.parameters?.())
      const next = await stepVisualExperiment(algorithm, request)
      previous.value = result.value
      snapshot.value = { request, result: next }
      start()
      publicSource.value = null
      savedId.value = null
    } catch (failure) {
      error.value = message(failure)
    } finally {
      busy.value = false
    }
  }

  async function save(copy = false) {
    if (!allowSave()) return
    if (!snapshot.value || busy.value || (!copy && savedId.value !== null)) return
    busy.value = true
    error.value = ''
    try {
      const record = await saveVisualExperiment(algorithm, snapshot.value.request, copy ? null : editId.value)
      markSaved(record.id)
    } catch (failure) {
      error.value = message(failure)
    } finally {
      busy.value = false
    }
  }

  async function open(id: number, editing = false) {
    if (!editing && !canOpen()) return
    if (busy.value) return
    busy.value = true
    historyError.value = ''
    try {
      const source = editing ? 'mine' : historyScope.value
      const record = await getVisualExperiment(algorithm, id)
      finish()
      previous.value = null
      snapshot.value = record.snapshot
      const run = record.snapshot.request
      samples.value = run.samples
      options.restore?.(run)
      selected.value = null
      markOpened(id, source, editing)
      error.value = ''
      if (location.hash === `#${algorithm}-history`) location.hash = algorithm
    } catch (failure) {
      historyError.value = message(failure)
    } finally {
      busy.value = false
    }
  }

  function message(failure: unknown) {
    if (failure instanceof TypeError) return '暂时无法连接实验服务，请检查本地服务。'
    return failure instanceof Error ? failure.message : '操作失败，请重试。'
  }

  const canOpen = connectCanvas(algorithm, () => busy.value, () => samples.value.length > 0, open)

  return {
    ...history, algorithm, samples, result, previous, selected, progress, running,
    busy, error, problem, addPoint, reset, advance, save, open,
  }
}
