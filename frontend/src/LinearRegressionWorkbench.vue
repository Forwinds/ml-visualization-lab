<script setup lang="ts">
import { computed, ref } from 'vue'
import { useExperimentHistory } from './api/useExperimentHistory'
import { allowSave, username } from './api/session'
import HistoryScope from './components/HistoryScope.vue'
import {
  fitOneStep, getExperiment, listExperiments, saveExperiment,
  type RegressionLine, type SamplePoint,
} from './api/experiments'
import LinearRegressionChart from './components/LinearRegressionChart.vue'
import { useAnimation } from './composables/useAnimation'
import { easeOut, lerp } from './utils/animation'

const maxPoints = 100
const points = ref<SamplePoint[]>([])
const line = ref<RegressionLine | null>(null)
const previousLine = ref<RegressionLine | null>(null)
const motion = useAnimation(450)
const { running: fitting } = motion
// Only the chart interpolates. Saving and the next step always use the real model.
const displayLine = computed(() => {
  const from = previousLine.value
  const to = line.value
  if (!fitting.value || !from || !to) return to
  const t = easeOut(motion.progress.value)
  return { slope: lerp(from.slope, to.slope, t), intercept: lerp(from.intercept, to.intercept, t) }
})
const step = ref(0)
const mse = ref<number | null>(null)
const previousMse = ref<number | null>(null)
const pending = ref(false)
const requestError = ref('')
const saving = ref(false)
const openingId = ref<number | null>(null)
const {
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas,
} = useExperimentHistory(listExperiments)
const saveError = ref('')
const workspace = ref<HTMLElement | null>(null)
const busy = computed(() => pending.value || saving.value || openingId.value !== null)
const historyDate = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })

function addPoint(point: SamplePoint) {
  if (line.value === null && points.value.length < maxPoints) {
    points.value.push(point)
  }
}

function startFitting() {
  if (points.value.length < 2 || line.value !== null) return
  line.value = { slope: 0, intercept: 0 }
  mse.value = points.value.reduce((sum, point) => sum + point.y ** 2, 0) / points.value.length
}

function editPoints() {
  motion.finish()
  line.value = null
  previousLine.value = null
  step.value = 0
  mse.value = null
  previousMse.value = null
  requestError.value = ''
  publicSource.value = null
  savedId.value = null
  saveError.value = ''
}

async function advance() {
  const currentLine = line.value
  if (!currentLine || busy.value || fitting.value) return
  pending.value = true
  requestError.value = ''
  saveError.value = ''

  try {
    const result = await fitOneStep(points.value, currentLine)
    previousLine.value = currentLine
    line.value = result.line
    previousMse.value = result.previousMse
    mse.value = result.mse
    step.value += 1
    if (currentLine.slope !== result.line.slope || currentLine.intercept !== result.line.intercept) motion.start()
    publicSource.value = null
    savedId.value = null
  } catch (error) {
    if (error instanceof DOMException && error.name === 'TimeoutError') {
      requestError.value = '请求超时，请重试这一步。'
    } else if (error instanceof TypeError) {
      requestError.value = '暂时无法发出请求，请检查本地开发服务。'
    } else {
      requestError.value = error instanceof Error ? error.message : '这一步失败了，请重试。'
    }
  } finally {
    pending.value = false
  }
}

async function saveCurrentExperiment(copy = false) {
  if (!allowSave()) return
  const currentLine = line.value
  const oldLine = previousLine.value
  const currentMse = mse.value
  const oldMse = previousMse.value
  if (busy.value || (!copy && savedId.value !== null) || !currentLine || !oldLine || currentMse === null || oldMse === null) return

  saving.value = true
  saveError.value = ''
  try {
    const record = await saveExperiment({
      points: points.value, line: currentLine, previousLine: oldLine, step: step.value,
      mse: currentMse, previousMse: oldMse,
    }, copy ? null : editId.value)
    markSaved(record.id)
  } catch (error) {
    saveError.value = recordError(error)
  } finally {
    saving.value = false
  }
}

async function openExperiment(id: number, editing = false) {
  if (!editing && !canOpen()) return
  if (busy.value) return
  openingId.value = id
  historyError.value = ''
  try {
    const source = editing ? 'mine' : historyScope.value
    const { snapshot } = await getExperiment(id)
    motion.finish()
    points.value = snapshot.points
    line.value = snapshot.line
    previousLine.value = snapshot.previousLine
    step.value = snapshot.step
    mse.value = snapshot.mse
    previousMse.value = snapshot.previousMse
    markOpened(id, source, editing)
    requestError.value = ''
    saveError.value = ''
    if (['', '#workbench', '#history'].includes(window.location.hash)) {
      window.location.hash = 'workbench'
      workspace.value?.focus({ preventScroll: true })
      workspace.value?.scrollIntoView({ block: 'start' })
    }
  } catch (error) {
    historyError.value = recordError(error)
  } finally {
    openingId.value = null
  }
}

function recordError(error: unknown) {
  if (error instanceof DOMException && error.name === 'TimeoutError') return '读取或保存超时，请重试。'
  if (error instanceof TypeError) return '无法连接实验记录服务，请检查本地开发服务。'
  return error instanceof Error ? error.message : '暂时无法访问实验记录，请重试。'
}
const canOpen = connectCanvas('linear-regression', () => busy.value, () => points.value.length > 0, openExperiment)
</script>

<template>
  <main id="workbench" ref="workspace" class="workspace" tabindex="-1" aria-labelledby="workbench-title">
    <header class="page-heading">
      <h1 id="workbench-title">一元线性回归</h1>
      <p>在坐标图上选点，逐步调整直线，观察均方误差如何变化。</p>
    </header>

    <div class="workbench">
      <section class="panel plot-panel" aria-labelledby="plot-heading">
        <div class="panel-heading">
          <h2 id="plot-heading">实验画布</h2>
          <span class="point-count sample-count">{{ points.length }} 个样本点</span>
        </div>
        <LinearRegressionChart
          :points="points"
          :line="displayLine"
          :previous-line="previousLine"
          :editable="line === null && points.length < maxPoints && !busy"
          @add-point="addPoint"
        />
        <p v-if="line" class="chart-hint">橙色竖线标出每个样本的预测误差。</p>
        <p v-else-if="points.length === maxPoints" class="chart-hint">已达到 100 个点。可以撤销一点或开始拟合。</p>
        <p v-else id="plot-instructions" class="chart-hint">点击画布添加样本，或用方向键移动光标、按 Enter 选点。</p>
      </section>

      <section class="panel controls" aria-labelledby="controls-heading">
        <div class="panel-heading">
          <h2 id="controls-heading">实验控制</h2>
          <span class="phase" :class="{ 'phase-fitting': line !== null }">{{ line ? '逐步拟合' : '选点' }}</span>
        </div>
        <template v-if="line === null">
          <p class="status-note">{{ points.length < 2 ? '至少添加两个样本点即可开始拟合。' : '样本已就绪，可以开始拟合。' }}</p>
          <p class="equation"><span>初始直线</span> <code>y = 0</code></p>
          <button type="button" :disabled="points.length < 2 || busy" @click="startFitting">开始拟合</button>
          <div class="secondary-actions">
            <button type="button" class="secondary" :disabled="points.length === 0 || busy" @click="points.pop()">撤销一点</button>
            <button type="button" class="secondary" :disabled="points.length === 0 || busy" @click="points = []">清空点集</button>
          </div>
        </template>
        <template v-else>
          <dl class="metrics" aria-live="polite">
            <div><dt>当前步数</dt><dd>{{ fitting ? step - 1 : step }}</dd></div>
            <div><dt>均方误差</dt><dd>{{ (fitting ? previousMse : mse)?.toFixed(4) }}</dd></div>
          </dl>
          <p v-if="previousMse !== null" class="status-note mse-change">
            上一步 {{ previousMse.toFixed(4) }} → 当前 {{ fitting ? '…' : mse?.toFixed(4) }}
          </p>
          <p v-if="displayLine" class="equation">
            <span>当前直线</span>
            <code>y = {{ displayLine.slope.toFixed(3) }}x {{ displayLine.intercept < 0 ? '−' : '+' }} {{ Math.abs(displayLine.intercept).toFixed(3) }}</code>
          </p>
          <button type="button" :disabled="busy || fitting" @click="advance">{{ pending || fitting ? '拟合中…' : '拟合一步' }}</button>
          <div class="secondary-actions">
            <button type="button" class="secondary" :disabled="busy" @click="editPoints">重新选点</button>
            <button type="button" class="secondary" :disabled="busy || step === 0 || savedId !== null" @click="saveCurrentExperiment()">
              {{ saving ? '保存中…' : !username ? '登录后保存实验' : editId !== null ? '保存修改' : publicSource !== null ? '保存个人副本' : '保存实验' }}
            </button>
          </div>
          <div v-if="editId !== null" class="edit-actions">
            <span>{{ savedId === editId ? '已保存' : '正在修改' }}实验 #{{ editId }}</span>
            <button type="button" class="secondary" :disabled="busy" @click="saveCurrentExperiment(true)">另存为新实验</button>
          </div>
          <p v-if="savedId !== null && editId === null" class="status-note" role="status">已保存为个人实验 #{{ savedId }}</p>
          <p v-if="requestError" class="error-text" role="alert">{{ requestError }}</p>
          <p v-if="saveError" class="error-text" role="alert">{{ saveError }}</p>
        </template>
      </section>
    </div>

    <section id="history" class="panel history" aria-labelledby="history-heading">
      <div class="panel-heading">
        <h2 id="history-heading">实验历史</h2>
        <span class="point-count">最近 50 条</span>
      </div>
      <HistoryScope v-model="historyScope" :disabled="busy" />
      <div v-if="historyError" class="history-retry">
        <p class="error-text" role="alert">{{ historyError }}</p>
        <button type="button" class="secondary" :disabled="historyLoading" @click="refreshHistory">重新读取</button>
      </div>
      <p v-else-if="historyLoading && history.length === 0" class="status-note" role="status">正在读取实验记录…</p>
      <p v-else-if="history.length === 0" class="status-note">{{ historyScope === 'public' ? '该算法暂无公开实验。' : '还没有个人记录，运行后点击「保存实验」即可保留进度。' }}</p>
      <ul v-if="history.length" class="history-list">
        <li v-for="record in history" :key="record.id">
          <div>
            <strong>实验 #{{ record.id }}</strong>
            <time :datetime="record.createdAt">{{ historyDate.format(new Date(record.createdAt)) }}</time>
          </div>
          <p>第 {{ record.step }} 步 · 均方误差 {{ record.mse.toFixed(4) }}</p>
          <button type="button" class="secondary" :disabled="busy || savedId === record.id" @click="openExperiment(record.id)">
            {{ openingId === record.id ? '打开中…' : savedId === record.id ? '当前实验' : '打开实验' }}
          </button>
        </li>
      </ul>
    </section>
  </main>
</template>
