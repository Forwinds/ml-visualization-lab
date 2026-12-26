<script setup lang="ts">
import { computed, ref } from 'vue'
import { useAnimation } from './composables/useAnimation'
import { useExperimentHistory } from './api/useExperimentHistory'
import { allowSave, username } from './api/session'
import HistoryScope from './components/HistoryScope.vue'
import {
  getPropagationExperiment, listPropagationExperiments, propagateOneStep, savePropagationExperiment,
  type PropagationPoint, type PropagationSnapshot, type SamplePoint,
} from './api/experiments'
import LabelPropagationChart from './components/LabelPropagationChart.vue'
import { propagatedLabel, propagationLabels, propagationStatus } from './components/propagationLabels'

const { progress, running, start, finish } = useAnimation(600)
const points = ref<PropagationPoint[]>([])
const selected = ref<number | null>(null)
const mode = ref<'add' | 'erase' | number>('add')
const classCount = ref(2)
const classOptions = [2, 3, 4, 5, 6]
const k = ref(3)
const snapshot = ref<PropagationSnapshot | null>(null)
const action = ref<'step' | 'save' | 'open' | null>(null)
const {
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas,
} = useExperimentHistory(listPropagationExperiments)
const error = ref('')
const workspace = ref<HTMLElement | null>(null)
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })

const visibleLabels = computed(() => propagationLabels.slice(0, classCount.value))
const usedLabels = computed(() => new Set(points.value.map(point => point.label)))
const missingLabels = computed(() => visibleLabels.value.filter(label => !usedLabels.value.has(label.id)))
const minimumClassCount = computed(() => points.value.reduce((minimum, point) => (
  point.label === null ? minimum : Math.max(minimum, point.label + 1)
), 2))
const selectedPoint = computed(() => selected.value === null ? null : points.value[selected.value])
const selectedScore = computed(() => selected.value === null ? undefined : snapshot.value?.result.scores[selected.value])
const selectedNeighbors = computed(() => selected.value === null ? [] : snapshot.value?.result.neighbors[selected.value] ?? [])
const unlabeledCount = computed(() => points.value.filter(point => point.label === null).length)
const classifiedCount = computed(() => points.value.filter((point, index) => (
  point.label === null && propagatedLabel(point, snapshot.value?.result.scores[index]) !== null
)).length)
const canAdvance = computed(() => !missingLabels.value.length && unlabeledCount.value > 0
  && k.value < points.value.length && !snapshot.value?.result.converged)
const setupHint = computed(() => {
  if (!points.value.length) return '添加样本后，每类至少标一个点，并留至少一个灰点。'
  if (missingLabels.value.length) return `还需要标记 ${missingLabels.value.map(label => label.name).join('、')}。`
  if (!unlabeledCount.value) return '请留至少一个未标记的灰点。'
  if (k.value >= points.value.length) return 'K 需小于样本数。'
  return ''
})
const plotHint = computed(() => {
  if (snapshot.value) return '悬停预览标签，点击查看分数和提供标签信息的邻居。'
  if (mode.value === 'add') return '点击画布添加灰色样本。也可以用方向键和 Enter 放点。'
  if (mode.value === 'erase') return '点击已有样本，清除它的初始标签。'
  return `点击已有样本，把它标为${propagationLabels[mode.value].name}。`
})

function changeClassCount() {
  if (typeof mode.value === 'number' && mode.value >= classCount.value) mode.value = 'add'
  error.value = ''
}

function addPoint(point: SamplePoint) {
  if (action.value || snapshot.value || mode.value !== 'add' || points.value.length >= 100) return
  points.value.push({ point, label: null })
  error.value = ''
}

function selectPoint(index: number) {
  if (action.value) return
  if (snapshot.value) {
    selected.value = index
    return
  }
  if (mode.value === 'add') return
  points.value[index].label = mode.value === 'erase' ? null : mode.value
  error.value = ''
}

function undoPoint() {
  points.value.pop()
}

function clearPlot() {
  points.value = []
  resetPropagation()
}

function resetPropagation() {
  finish()
  snapshot.value = null
  selected.value = null
  publicSource.value = null
  savedId.value = null
  mode.value = 'add'
  error.value = ''
}

async function advance() {
  if (running.value || !canAdvance.value || action.value) return
  action.value = 'step'
  error.value = ''
  try {
    const request = { points: points.value, k: k.value, classCount: classCount.value, scores: snapshot.value?.result.scores }
    const result = await propagateOneStep(request)
    snapshot.value = { request, result, step: (snapshot.value?.step ?? 0) + 1 }
    start()
    publicSource.value = null
    savedId.value = null
  } catch (failure) {
    error.value = message(failure)
  } finally {
    action.value = null
  }
}

async function save(copy = false) {
  if (!allowSave()) return
  if (action.value || !snapshot.value || (!copy && savedId.value !== null)) return
  action.value = 'save'
  error.value = ''
  try {
    const record = await savePropagationExperiment(snapshot.value, copy ? null : editId.value)
    markSaved(record.id)
  } catch (failure) {
    error.value = message(failure)
  } finally {
    action.value = null
  }
}

async function open(id: number, editing = false) {
  if (!editing && !canOpen()) return
  if (action.value) return
  action.value = 'open'
  historyError.value = ''
  try {
    const source = editing ? 'mine' : historyScope.value
    const record = await getPropagationExperiment(id)
    finish()
    snapshot.value = record.snapshot
    points.value = record.snapshot.request.points
    k.value = record.snapshot.request.k
    classCount.value = record.snapshot.request.classCount
    selected.value = null
    markOpened(id, source, editing)
    mode.value = 'add'
    error.value = ''
    if (window.location.hash.startsWith('#label-propagation')) {
      window.location.hash = 'label-propagation'
      workspace.value?.focus({ preventScroll: true })
      workspace.value?.scrollIntoView({ block: 'start' })
    }
  } catch (failure) {
    historyError.value = message(failure)
  } finally {
    action.value = null
  }
}

function message(failure: unknown) {
  if (failure instanceof DOMException && failure.name === 'TimeoutError') return '请求超时，请重试。'
  if (failure instanceof TypeError) return '暂时无法连接实验服务，请检查本地服务。'
  return failure instanceof Error ? failure.message : '操作失败，请重试。'
}
const canOpen = connectCanvas('label-propagation', () => action.value !== null, () => points.value.length > 0, open)
</script>

<template>
  <main id="label-propagation" ref="workspace" class="workspace" tabindex="-1" aria-labelledby="propagation-title">
    <header class="page-heading">
      <h1 id="propagation-title">标签传播</h1>
      <p>先标记少数样本，再观察邻居的标签怎样一轮一轮传给其他点。</p>
    </header>

    <div class="workbench">
      <section class="panel plot-panel" aria-labelledby="propagation-plot-heading">
        <div class="panel-heading">
          <h2 id="propagation-plot-heading">实验画布</h2>
          <span class="point-count sample-count">{{ points.length }} 个样本点</span>
        </div>
        <LabelPropagationChart :progress="progress" :previous-scores="snapshot?.request.scores" :samples="points" :class-count="classCount" :result="snapshot?.result ?? null" :selected="selected"
          :editable="!action && !snapshot && mode === 'add' && points.length < 100"
          @add-point="addPoint" @select-point="selectPoint" />
        <p id="propagation-plot-instructions" class="chart-hint">{{ plotHint }}</p>
      </section>

      <section class="panel controls" aria-labelledby="propagation-controls-heading">
        <div class="panel-heading">
          <h2 id="propagation-controls-heading">实验控制</h2>
          <span v-if="snapshot?.result.converged" class="phase phase-fitting">已稳定</span>
        </div>
        <div class="cluster-field">
          <label for="propagation-class-count">类别数</label>
          <select id="propagation-class-count" v-model.number="classCount" :disabled="action !== null || snapshot !== null"
            :aria-describedby="!snapshot && minimumClassCount > 2 ? 'propagation-class-limit' : undefined" @change="changeClassCount">
            <option v-for="count in classOptions" :key="count" :value="count" :disabled="count < minimumClassCount">{{ count }}</option>
          </select>
        </div>
        <p v-if="!snapshot && minimumClassCount > 2" id="propagation-class-limit" class="class-limit">
          减少类别前，请清除将被移除的类别标签。
        </p>
        <div v-if="!snapshot" class="knn-tools propagation-tools" role="group" aria-label="样本标记工具">
          <button type="button" class="secondary" :aria-pressed="mode === 'add'" :disabled="action !== null" @click="mode = 'add'">添加样本</button>
          <button type="button" class="secondary" :aria-pressed="mode === 'erase'" :disabled="action !== null" @click="mode = 'erase'">清除标签</button>
          <button v-for="label in visibleLabels" :key="label.id" type="button" class="secondary knn-tool"
            :aria-pressed="mode === label.id" :disabled="action !== null" @click="mode = label.id">
            <i :style="{ background: label.color }" aria-hidden="true"></i>标为 {{ label.name.slice(-1) }}
          </button>
        </div>
        <div class="cluster-field">
          <label for="propagation-k">邻居数 K</label>
          <select id="propagation-k" v-model.number="k" :disabled="action !== null || snapshot !== null">
            <option v-for="count in 9" :key="count" :value="count">{{ count }}</option>
          </select>
        </div>
        <p v-if="!snapshot && setupHint" class="status-note" role="status">{{ setupHint }}</p>
        <dl v-if="snapshot" class="metrics" aria-live="polite">
          <div><dt>传播轮次</dt><dd>{{ snapshot.step }}</dd></div>
          <div><dt>已获得类别</dt><dd>{{ classifiedCount }} / {{ unlabeledCount }}</dd></div>
        </dl>

        <div v-if="points.length" class="knn-point-list propagation-point-list" role="group" aria-label="查看或标记样本点">
          <button v-for="(_, index) in points" :key="index" type="button" class="secondary knn-point"
            :class="{ 'knn-point-active': selected === index }" :aria-pressed="selected === index" @click="selectPoint(index)">
            P{{ index + 1 }}
          </button>
        </div>
        <div v-if="selectedPoint && selectedScore && selected !== null" class="knn-result" aria-live="polite">
          <p class="prediction"><span>P{{ selected + 1 }} 标签</span> <strong>{{ propagationStatus(selectedPoint, selectedScore) }}</strong></p>
          <p class="status-note" v-if="selectedPoint.label !== null">你手动标记的点，标签在每一轮都保持固定。</p>
          <dl class="propagation-scores score-bars">
            <div v-for="label in visibleLabels" :key="label.id">
              <dt>{{ label.name }} 分数</dt><dd>
                <span class="vote-track" aria-hidden="true"><i :style="{ background: label.color, width: 100 * selectedScore.values[label.id] + '%' }"></i></span>
                {{ selectedScore.values[label.id].toFixed(3) }}
              </dd>
            </div>
          </dl>
          <p v-if="selectedPoint.label === null" class="status-note">
            邻居 {{ selectedNeighbors.map(index => `P${index + 1}`).join('、') }}
          </p>
        </div>
        <button type="button" :disabled="running || action !== null || !canAdvance" @click="advance">{{ running || action === 'step' ? '传播中…' : '传播一步' }}</button>
        <div v-if="!snapshot" class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null || !points.length" @click="undoPoint">撤销一点</button>
          <button type="button" class="secondary" :disabled="action !== null || !points.length" @click="clearPlot">清空画布</button>
        </div>
        <div v-else class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null" @click="resetPropagation">重新标记</button>
          <button type="button" class="secondary" :disabled="action !== null || savedId !== null" @click="save()">
            {{ action === 'save' ? '保存中…' : !username ? '登录后保存实验' : editId !== null ? '保存修改' : publicSource !== null ? '保存个人副本' : '保存实验' }}
          </button>
        </div>
        <div v-if="editId !== null" class="edit-actions">
          <span>{{ savedId === editId ? '已保存' : '正在修改' }}实验 #{{ editId }}</span>
          <button type="button" class="secondary" :disabled="action !== null" @click="save(true)">另存为新实验</button>
        </div>
        <p v-if="savedId !== null && editId === null" class="status-note" role="status">已保存为个人实验 #{{ savedId }}</p>
        <p v-if="error" class="error-text" role="alert">{{ error }}</p>
      </section>
    </div>

    <section id="label-propagation-history" class="panel history" aria-labelledby="propagation-history-heading">
      <div class="panel-heading">
        <h2 id="propagation-history-heading">实验历史</h2>
        <span class="point-count">最近 50 条</span>
      </div>
      <HistoryScope v-model="historyScope" :disabled="action !== null" />
      <div v-if="historyError" class="history-retry">
        <p class="error-text" role="alert">{{ historyError }}</p>
        <button type="button" class="secondary" :disabled="historyLoading" @click="refreshHistory">重新读取</button>
      </div>
      <p v-else-if="historyLoading && !history.length" class="status-note" role="status">正在读取实验记录…</p>
      <p v-else-if="!history.length" class="status-note">{{ historyScope === 'public' ? '该算法暂无公开实验。' : '还没有个人记录，运行后点击「保存实验」即可保留进度。' }}</p>
      <ul v-if="history.length" class="history-list">
        <li v-for="record in history" :key="record.id">
          <div><strong>实验 #{{ record.id }}</strong> <time :datetime="record.createdAt">{{ date.format(new Date(record.createdAt)) }}</time></div>
          <p>第 {{ record.step }} 轮 · 已获得类别 {{ percent.format(record.coverage) }}</p>
          <button type="button" class="secondary" :disabled="action !== null || savedId === record.id" @click="open(record.id)">
            {{ savedId === record.id ? '当前实验' : '打开实验' }}
          </button>
        </li>
      </ul>
    </section>
  </main>
</template>
