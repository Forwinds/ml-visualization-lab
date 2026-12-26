<script setup lang="ts">
import { computed, ref } from 'vue'
import { useExperimentHistory } from './api/useExperimentHistory'
import { allowSave, username } from './api/session'
import HistoryScope from './components/HistoryScope.vue'
import {
  getLogisticRegressionExperiment, listLogisticRegressionExperiments, saveLogisticRegressionExperiment, trainLogisticRegression,
  type KnnSample, type LogisticRegressionSnapshot, type SamplePoint,
} from './api/experiments'
import LogisticRegressionChart from './components/LogisticRegressionChart.vue'
import { useAnimation } from './composables/useAnimation'
import { knnLabels } from './components/knnLabels'

const labels = knnLabels.slice(0, 2)
const { progress, running, start, finish } = useAnimation(450)
const samples = ref<KnnSample[]>([])
const label = ref(0)
const snapshot = ref<LogisticRegressionSnapshot | null>(null)
const probe = ref<SamplePoint | null>(null)
const action = ref<'train' | 'save' | 'open' | null>(null)
const {
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas,
} = useExperimentHistory(listLogisticRegressionExperiments)
const error = ref('')
const workspace = ref<HTMLElement | null>(null)
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })

const step = computed(() => snapshot.value?.request.step ?? 0)
const result = computed(() => snapshot.value?.result ?? null)
const hasBothClasses = computed(() => new Set(samples.value.map(sample => sample.label)).size === 2)
const editable = computed(() => !snapshot.value && !action.value && samples.value.length < 100)
const prediction = computed(() => {
  const point = probe.value
  const model = result.value?.model
  if (!point || !model) return null
  const score = model.wx * point.x + model.wy * point.y + model.bias
  return { label: score >= 0 ? 1 : 0, probability: 1 / (1 + Math.exp(-score)) }
})

function addPoint(point: SamplePoint) {
  if (!editable.value) return
  samples.value.push({ point, label: label.value })
  error.value = ''
}

function undoPoint() {
  samples.value.pop()
  error.value = ''
}

function resetModel() {
  finish()
  snapshot.value = null
  probe.value = null
  publicSource.value = null
  savedId.value = null
  error.value = ''
}

function clearPlot() {
  samples.value = []
  label.value = 0
  resetModel()
}

async function advance() {
  if (action.value || running.value || !hasBothClasses.value || step.value >= 1000) return
  action.value = 'train'
  error.value = ''
  try {
    const request = { samples: samples.value, step: step.value + 1 }
    snapshot.value = { request, result: await trainLogisticRegression(request) }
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
    const record = await saveLogisticRegressionExperiment(snapshot.value.request, copy ? null : editId.value)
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
    const record = await getLogisticRegressionExperiment(id)
    finish()
    snapshot.value = record.snapshot
    samples.value = record.snapshot.request.samples
    probe.value = null
    markOpened(id, source, editing)
    error.value = ''
    if (window.location.hash.startsWith('#logistic-regression')) {
      window.location.hash = 'logistic-regression'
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
const canOpen = connectCanvas('logistic-regression', () => action.value !== null, () => samples.value.length > 0, open)
</script>

<template>
  <main id="logistic-regression" ref="workspace" class="workspace" tabindex="-1" aria-labelledby="logistic-title">
    <header class="page-heading">
      <h1 id="logistic-title">逻辑回归分类</h1>
      <p>用 A、B 两类样本训练模型，观察分类边界如何随梯度下降移动。</p>
    </header>

    <div class="workbench">
      <section class="panel plot-panel" aria-labelledby="logistic-plot-heading">
        <div class="panel-heading">
          <h2 id="logistic-plot-heading">实验画布</h2>
          <span class="point-count sample-count">{{ samples.length }} 个样本点</span>
        </div>
        <LogisticRegressionChart :samples="samples" :result="result" :probe="probe" :editable="editable" :progress="progress"
          @add-point="addPoint" @inspect="probe = $event" />
        <p id="logistic-plot-instructions" class="chart-hint">
          <template v-if="result">点击画布上的任意位置，或用方向键和 Enter 查看该位置属于 B 类的概率。</template>
          <template v-else-if="samples.length === 100">已添加 100 个样本，可以撤销后再添加。</template>
          <template v-else>选好类别后，点击画布放点。也可以用方向键和 Enter 放点。</template>
        </p>
      </section>

      <section class="panel controls" aria-labelledby="logistic-controls-heading">
        <div class="panel-heading">
          <h2 id="logistic-controls-heading">实验控制</h2>
          <span v-if="step === 1000" class="phase phase-fitting">已达 1000 步</span>
        </div>
        <div v-if="!result" class="knn-tools propagation-tools" role="group" aria-label="样本类别">
          <button v-for="item in labels" :key="item.id" type="button" class="secondary knn-tool"
            :aria-pressed="label === item.id" :disabled="action !== null" @click="label = item.id">
            <i :style="{ background: item.color }" aria-hidden="true"></i>{{ item.name }}
          </button>
        </div>
        <p v-if="!hasBothClasses" class="status-note">A、B 两类各放至少一个样本后即可训练。</p>
        <dl v-if="result" class="metrics" aria-live="polite">
          <div><dt>训练步数</dt><dd>{{ step }}</dd></div>
          <div><dt>样本分类准确率</dt><dd>{{ percent.format(result.accuracy) }}</dd></div>
        </dl>
        <div v-if="result" class="knn-result">
          <p class="prediction"><span>交叉熵损失</span><strong>{{ result.previousLoss.toFixed(4) }} → {{ result.loss.toFixed(4) }}</strong></p>
          <p class="status-note" v-if="result.model.wx || result.model.wy">边界对应 B 类概率 50%。学习率固定为 0.8。</p>
          <p class="status-note" v-else>模型目前对各位置给出同样的概率，画布上没有分类边界。</p>
        </div>
        <button type="button" :disabled="action !== null || running || !hasBothClasses || step >= 1000" @click="advance">
          {{ action === 'train' || running ? '训练中…' : '训练一步' }}
        </button>
        <div v-if="!result" class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null || !samples.length" @click="undoPoint">撤销一点</button>
          <button type="button" class="secondary" :disabled="action !== null || !samples.length" @click="clearPlot">清空画布</button>
        </div>
        <div v-else class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null" @click="resetModel">返回选点</button>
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

        <div v-if="probe && prediction" class="knn-result logistic-prediction" aria-live="polite">
          <p class="prediction"><span>位置预测</span><strong :style="{ color: labels[prediction.label].color }">{{ labels[prediction.label].name }}</strong></p>
          <dl class="propagation-scores">
            <div><dt>B 类概率</dt><dd>{{ percent.format(prediction.probability) }}</dd></div>
            <div><dt>坐标</dt><dd>({{ probe.x.toFixed(2) }}, {{ probe.y.toFixed(2) }})</dd></div>
          </dl>
          <p v-if="prediction.probability === 0.5" class="status-note">概率恰好为 50% 时归入 B 类。</p>
        </div>
      </section>
    </div>

    <section id="logistic-regression-history" class="panel history" aria-labelledby="logistic-history-heading">
      <div class="panel-heading">
        <h2 id="logistic-history-heading">实验历史</h2>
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
          <p>训练 {{ record.step }} 步 · 交叉熵损失 {{ record.loss.toFixed(4) }}</p>
          <button type="button" class="secondary" :disabled="action !== null || savedId === record.id" @click="open(record.id)">
            {{ savedId === record.id ? '当前实验' : '打开实验' }}
          </button>
        </li>
      </ul>
    </section>
  </main>
</template>
