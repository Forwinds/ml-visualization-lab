<script setup lang="ts">
import { computed, ref } from 'vue'
import { useAnimation } from './composables/useAnimation'
import { useExperimentHistory } from './api/useExperimentHistory'
import { allowSave, username } from './api/session'
import HistoryScope from './components/HistoryScope.vue'
import {
  getDecisionTreeExperiment, listDecisionTreeExperiments, saveDecisionTreeExperiment, splitDecisionTree,
  type DecisionTreeResult, type DecisionTreeSample, type SamplePoint,
} from './api/experiments'
import DecisionTreeChart from './components/DecisionTreeChart.vue'
import { knnLabels } from './components/knnLabels'

const { progress, running, start, finish } = useAnimation(600)
const labels = knnLabels.slice(0, 2)
const samples = ref<DecisionTreeSample[]>([])
const label = ref(0)
const result = ref<DecisionTreeResult | null>(null)
const selected = ref<number | null>(null)
const action = ref<'split' | 'save' | 'open' | null>(null)
const {
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas,
} = useExperimentHistory(listDecisionTreeExperiments)
const error = ref('')
const workspace = ref<HTMLElement | null>(null)
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })

const step = computed(() => result.value?.cuts.length ?? 0)
const latestCut = computed(() => result.value?.cuts[step.value - 1])
const activeRegion = computed(() => result.value?.regions.find(region => region.id === selected.value))
const hasBothClasses = computed(() => new Set(samples.value.map(sample => sample.label)).size === 2)
const editable = computed(() => !result.value && !action.value && samples.value.length < 100)

function addPoint(point: SamplePoint) {
  if (!editable.value) return
  samples.value.push({ point, label: label.value })
  error.value = ''
}

function undoPoint() {
  samples.value.pop()
  error.value = ''
}

function resetTree() {
  finish()
  result.value = null
  selected.value = null
  publicSource.value = null
  savedId.value = null
  error.value = ''
}

function clearPlot() {
  samples.value = []
  label.value = 0
  resetTree()
}

async function advance() {
  if (running.value || action.value || !hasBothClasses.value || result.value?.finished) return
  action.value = 'split'
  error.value = ''
  try {
    result.value = await splitDecisionTree({ samples: samples.value, step: step.value + 1 })
    start()
    if (!activeRegion.value) selected.value = null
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
  if (action.value || !step.value || (!copy && savedId.value !== null)) return
  action.value = 'save'
  error.value = ''
  try {
    const record = await saveDecisionTreeExperiment({ samples: samples.value, step: step.value }, copy ? null : editId.value)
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
    const { snapshot } = await getDecisionTreeExperiment(id)
    finish()
    samples.value = snapshot.request.samples
    result.value = snapshot.result
    selected.value = null
    markOpened(id, source, editing)
    error.value = ''
    if (window.location.hash.startsWith('#decision-tree')) {
      window.location.hash = 'decision-tree'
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
const canOpen = connectCanvas('decision-tree', () => action.value !== null, () => samples.value.length > 0, open)
</script>

<template>
  <main id="decision-tree" ref="workspace" class="workspace" tabindex="-1" aria-labelledby="decision-tree-title">
    <header class="page-heading">
      <h1 id="decision-tree-title">决策树分类</h1>
      <p>观察决策树如何用一条条切线把 A、B 两类样本分开。</p>
    </header>

    <div class="workbench">
      <section class="panel plot-panel" aria-labelledby="decision-tree-plot-heading">
        <div class="panel-heading">
          <h2 id="decision-tree-plot-heading">实验画布</h2>
          <span class="point-count sample-count">{{ samples.length }} 个样本点</span>
        </div>
        <DecisionTreeChart :progress="progress" :samples="samples" :result="result" :selected="selected" :editable="editable"
          @add-point="addPoint" @select-region="selected = $event" />
        <p id="decision-tree-plot-instructions" class="chart-hint">
          <template v-if="result">点击画布上的区域，或用右侧的区域按钮查看详情。</template>
          <template v-else-if="samples.length === 100">已添加 100 个样本，可以撤销后再添加。</template>
          <template v-else>选好类别后，点击画布放点。也可以用方向键和 Enter 放点。</template>
        </p>
      </section>

      <section class="panel controls" aria-labelledby="decision-tree-controls-heading">
        <div class="panel-heading">
          <h2 id="decision-tree-controls-heading">实验控制</h2>
          <span v-if="result?.finished" class="phase phase-fitting">无法继续分裂</span>
        </div>
        <div v-if="!result" class="knn-tools propagation-tools" role="group" aria-label="样本类别">
          <button v-for="item in labels" :key="item.id" type="button" class="secondary knn-tool"
            :aria-pressed="label === item.id" :disabled="action !== null" @click="label = item.id">
            <i :style="{ background: item.color }" aria-hidden="true"></i>{{ item.name }}
          </button>
        </div>
        <p v-if="!result && !hasBothClasses" class="status-note">A、B 两类各放至少一个样本后即可分裂。</p>
        <p v-if="result && !step" class="status-note">这些样本无法用横线或竖线分开。可以返回选点调整样本。</p>
        <dl v-if="result" class="metrics" aria-live="polite">
          <div><dt>分裂次数</dt><dd>{{ step }}</dd></div>
          <div><dt>样本分类准确率</dt><dd>{{ percent.format(result.accuracy) }}</dd></div>
        </dl>
        <div v-if="latestCut" class="knn-result">
          <p class="prediction"><span>最新切线</span><strong>{{ latestCut.axis }} = {{ latestCut.threshold.toFixed(3) }}</strong></p>
          <p class="status-note">基尼不纯度 {{ latestCut.before.toFixed(3) }} → {{ latestCut.after.toFixed(3) }}（切分后按样本数加权）。</p>
        </div>
        <button type="button" :disabled="running || action !== null || !hasBothClasses || result?.finished" @click="advance">
          {{ running || action === 'split' ? '分裂中…' : '分裂一步' }}
        </button>
        <div v-if="!result" class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null || !samples.length" @click="undoPoint">撤销一点</button>
          <button type="button" class="secondary" :disabled="action !== null || !samples.length" @click="clearPlot">清空画布</button>
        </div>
        <div v-else class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null" @click="resetTree">返回选点</button>
          <button type="button" class="secondary" :disabled="action !== null || !step || savedId !== null" @click="save()">
            {{ action === 'save' ? '保存中…' : !username ? '登录后保存实验' : editId !== null ? '保存修改' : publicSource !== null ? '保存个人副本' : '保存实验' }}
          </button>
        </div>
        <div v-if="editId !== null" class="edit-actions">
          <span>{{ savedId === editId ? '已保存' : '正在修改' }}实验 #{{ editId }}</span>
          <button type="button" class="secondary" :disabled="action !== null" @click="save(true)">另存为新实验</button>
        </div>
        <p v-if="savedId !== null && editId === null" class="status-note" role="status">已保存为个人实验 #{{ savedId }}</p>
        <p v-if="error" class="error-text" role="alert">{{ error }}</p>

        <div v-if="result" class="knn-point-list propagation-point-list" role="group" aria-label="查看区域">
          <button v-for="region in result.regions" :key="region.id" type="button" class="secondary knn-point"
            :class="{ 'knn-point-active': selected === region.id }" :aria-pressed="selected === region.id"
            @click="selected = region.id">R{{ region.id }}</button>
        </div>
        <div v-if="activeRegion" class="knn-result tree-region" aria-live="polite">
          <p class="prediction"><span>R{{ activeRegion.id }} 区域预测</span>
            <strong>{{ activeRegion.aCount >= activeRegion.bCount ? '类别 A' : '类别 B' }}</strong>
          </p>
          <dl class="propagation-scores">
            <div><dt>A 类样本</dt><dd>{{ activeRegion.aCount }}</dd></div>
            <div><dt>B 类样本</dt><dd>{{ activeRegion.bCount }}</dd></div>
            <div><dt>基尼不纯度</dt><dd>{{ activeRegion.impurity.toFixed(3) }}</dd></div>
          </dl>
          <p v-if="activeRegion.aCount === activeRegion.bCount" class="status-note">样本数并列时取类别 A。</p>
        </div>
      </section>
    </div>

    <section id="decision-tree-history" class="panel history" aria-labelledby="decision-tree-history-heading">
      <div class="panel-heading">
        <h2 id="decision-tree-history-heading">实验历史</h2>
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
          <p>分裂 {{ record.step }} 次 · 样本分类准确率 {{ percent.format(record.accuracy) }}</p>
          <button type="button" class="secondary" :disabled="action !== null || savedId === record.id" @click="open(record.id)">
            {{ savedId === record.id ? '当前实验' : '打开实验' }}
          </button>
        </li>
      </ul>
    </section>
  </main>
</template>
