<script setup lang="ts">
import { computed, ref } from 'vue'
import { useAnimation } from './composables/useAnimation'
import { useExperimentHistory } from './api/useExperimentHistory'
import { allowSave, username } from './api/session'
import HistoryScope from './components/HistoryScope.vue'
import {
  classifyKnn, getKnnExperiment, listKnnExperiments, saveKnnExperiment,
  type KnnSample, type KnnSnapshot, type SamplePoint,
} from './api/experiments'
import KnnChart from './components/KnnChart.vue'
import { knnLabels } from './components/knnLabels'

const { progress, running, start, finish } = useAnimation(300)
const samples = ref<KnnSample[]>([])
const queries = ref<SamplePoint[]>([])
const classCount = ref(3)
const classOptions = [2, 3, 4, 5, 6]
const maxQueries = 30
const selectedQuery = ref<number | null>(null)
const mode = ref<number | 'query'>(0)
const k = ref(3)
const step = ref(0)
const snapshot = ref<KnnSnapshot | null>(null)
const action = ref<'classify' | 'save' | 'open' | null>(null)
const {
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas,
} = useExperimentHistory(listKnnExperiments)
const error = ref('')
const workspace = ref<HTMLElement | null>(null)
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })

const visibleLabels = computed(() => knnLabels.slice(0, classCount.value))
const minimumClassCount = computed(() => samples.value.reduce((minimum, sample) => Math.max(minimum, sample.label + 1), 2))
const hasTwoClasses = computed(() => new Set(samples.value.map(sample => sample.label)).size >= 2)
const activeQuery = computed(() => {
  const index = selectedQuery.value
  return index !== null && index < queries.value.length ? index : null
})
const activeResult = computed(() => activeQuery.value === null ? undefined : snapshot.value?.result.predictions[activeQuery.value])
const canEdit = computed(() => !action.value && (
  mode.value === 'query' ? queries.value.length < maxQueries : samples.value.length < 100
))
const instructions = computed(() => {
  if (!hasTwoClasses.value) return '请先放置至少两个不同类别的样本。'
  if (!queries.value.length) return '选「待分类点」，再在画布上添加一个或多个点。'
  if (k.value > samples.value.length) return 'K 不能超过样本数，请调小 K 或再放几个样本。'
  return '调整 K 后，点击「开始分类」查看这一轮的投票。'
})
const canClassify = computed(() => queries.value.length > 0 && k.value <= samples.value.length && hasTwoClasses.value)
const winner = computed(() => activeResult.value ? knnLabels[activeResult.value.prediction] : null)
const tied = computed(() => {
  const result = activeResult.value
  return result ? result.votes.filter(vote => vote === result.votes[result.prediction]).length > 1 : false
})

function invalidateResult() {
  finish()
  snapshot.value = null
  selectedQuery.value = null
  publicSource.value = null
  savedId.value = null
  error.value = ''
}

function changeClassCount() {
  if (mode.value !== 'query' && mode.value >= classCount.value) mode.value = 0
  invalidateResult()
}

function addPoint(point: SamplePoint) {
  if (!canEdit.value) return
  if (mode.value === 'query') {
    const existing = queries.value.findIndex(query => query.x === point.x && query.y === point.y)
    if (existing >= 0) {
      selectQuery(existing)
      return
    }
    queries.value.push(point)
  } else {
    samples.value.push({ point, label: mode.value })
  }
  invalidateResult()
}

function selectQuery(index: number) {
  if (snapshot.value) selectedQuery.value = index
}

function undoSample() {
  samples.value.pop()
  invalidateResult()
}

function undoQuery() {
  queries.value.pop()
  invalidateResult()
}

function clearPlot() {
  samples.value = []
  queries.value = []
  mode.value = 0
  step.value = 0
  invalidateResult()
}

async function classify() {
  if (running.value || action.value || !canClassify.value) return
  action.value = 'classify'
  error.value = ''
  try {
    const request = { samples: samples.value, queries: queries.value, k: k.value, classCount: classCount.value }
    const result = await classifyKnn(request)
    step.value++
    snapshot.value = { request, result, step: step.value }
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
    const record = await saveKnnExperiment(snapshot.value, copy ? null : editId.value)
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
    const record = await getKnnExperiment(id)
    const { request, step: savedStep } = record.snapshot
    finish()
    samples.value = request.samples
    queries.value = request.queries
    classCount.value = request.classCount
    selectedQuery.value = null
    k.value = request.k
    step.value = savedStep
    snapshot.value = record.snapshot
    markOpened(id, source, editing)
    mode.value = 'query'
    error.value = ''
    if (window.location.hash.startsWith('#knn')) {
      window.location.hash = 'knn'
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
const canOpen = connectCanvas('knn', () => action.value !== null, () => samples.value.length > 0 || queries.value.length > 0, open)
</script>

<template>
  <main id="knn" ref="workspace" class="workspace" tabindex="-1" aria-labelledby="knn-title">
    <header class="page-heading">
      <h1 id="knn-title">KNN 分类</h1>
      <p>放置带标签的样本，为多个点分类，再比较它们各自的邻居和投票。</p>
    </header>

    <div class="workbench">
      <section class="panel plot-panel" aria-labelledby="knn-plot-heading">
        <div class="panel-heading">
          <h2 id="knn-plot-heading">实验画布</h2>
          <span class="point-count sample-count">{{ samples.length }} 个样本点</span>
        </div>
        <KnnChart :progress="progress"
          :samples="samples"
          :queries="queries"
          :results="snapshot?.result.predictions ?? []"
          :active-query="activeQuery"
          :class-count="classCount"
          :editable="canEdit"
          :choosing-query="mode === 'query'"
          @add-point="addPoint"
          @select-query="selectQuery"
        />
        <p id="knn-plot-instructions" class="chart-hint">
          <template v-if="snapshot">悬停可预览类别。点击待分类点，查看邻居连线和右侧票数。</template>
          <template v-else-if="mode === 'query' && queries.length < maxQueries">点击画布添加待分类点，也可以用方向键和 Enter。</template>
          <template v-else-if="mode === 'query'">已放置 {{ maxQueries }} 个待分类点，可以撤销一个再添加。</template>
          <template v-else-if="samples.length === 100">已放置 100 个样本，可以撤销样本或设置待分类点。</template>
          <template v-else>选择类别后，在画布上添加样本，也可以用方向键和 Enter。</template>
        </p>
      </section>

      <section class="panel controls" aria-labelledby="knn-controls-heading">
        <h2 id="knn-controls-heading">实验控制</h2>
        <div class="cluster-field">
          <label for="knn-class-count">类别数</label>
          <select id="knn-class-count" v-model.number="classCount" :disabled="action !== null"
            :aria-describedby="minimumClassCount > 2 ? 'knn-class-limit' : undefined" @change="changeClassCount">
            <option v-for="count in classOptions" :key="count" :value="count" :disabled="count < minimumClassCount">{{ count }}</option>
          </select>
        </div>
        <p v-if="minimumClassCount > 2" id="knn-class-limit" class="class-limit">
          减少类别前，请撤销或清空较高类别的样本。
        </p>
        <div class="knn-tools" role="group" aria-label="画布选点工具">
          <button
            v-for="label in visibleLabels" :key="label.id" type="button" class="secondary knn-tool"
            :aria-pressed="mode === label.id" :disabled="action !== null" @click="mode = label.id"
          >
            <i :style="{ background: label.color }" aria-hidden="true"></i>{{ label.name }}
          </button>
          <button type="button" class="secondary knn-query" :aria-pressed="mode === 'query'" :disabled="action !== null" @click="mode = 'query'">
            <i class="query-key" aria-hidden="true"></i>待分类点
          </button>
        </div>
        <div class="cluster-field">
          <label for="knn-k">邻居数 K</label>
          <select id="knn-k" v-model.number="k" :disabled="action !== null" @change="invalidateResult">
            <option v-for="count in 9" :key="count" :value="count">{{ count }}</option>
          </select>
        </div>
        <p v-if="!snapshot" class="status-note">{{ instructions }}</p>
        <div v-if="snapshot" class="knn-point-list" role="group" aria-label="选择待分类点">
          <button v-for="(_, index) in queries" :key="index" type="button" class="secondary knn-point"
            :class="{ 'knn-point-active': activeQuery === index }" :aria-pressed="selectedQuery === index" @click="selectQuery(index)">
            Q{{ index + 1 }}
          </button>
        </div>
        <div v-if="activeResult && winner && activeQuery !== null" class="knn-result" aria-live="polite">
          <p class="prediction"><span>Q{{ activeQuery + 1 }} 分类结果</span> <strong :style="{ color: winner.color }">{{ winner.name }}</strong></p>
          <ul class="vote-list" aria-label="各类别票数">
            <li v-for="label in visibleLabels" :key="label.id">
              <span>{{ label.name }}</span>
              <div class="vote-track" aria-hidden="true"><i :style="{
                background: label.color, width: `${100 * activeResult.votes[label.id] / k}%`,
              }"></i></div>
              <strong>{{ activeResult.votes[label.id] }} 票</strong>
            </li>
          </ul>
          <p v-if="tied" class="status-note">票数并列，取并列类别中距离最近的邻居所属的类别。</p>
        </div>
        <button type="button" :disabled="running || action !== null || !canClassify" @click="classify">{{ running || action === 'classify' ? '分类中…' : '开始分类' }}</button>
        <div class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null || !samples.length" @click="undoSample">撤销样本</button>
          <button type="button" class="secondary" :disabled="action !== null || !queries.length" @click="undoQuery">撤销待分类点</button>
        </div>
        <div class="secondary-actions">
          <button type="button" class="secondary" :disabled="action !== null || (!samples.length && !queries.length)" @click="clearPlot">清空画布</button>
          <button type="button" class="secondary" :disabled="action !== null || !snapshot || savedId !== null" @click="save()">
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

    <section id="knn-history" class="panel history" aria-labelledby="knn-history-heading">
      <div class="panel-heading">
        <h2 id="knn-history-heading">实验历史</h2>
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
          <div>
            <strong>实验 #{{ record.id }}</strong>
            <time :datetime="record.createdAt">{{ date.format(new Date(record.createdAt)) }}</time>
          </div>
          <p>第 {{ record.step }} 次分类 · 平均获胜票占比 {{ percent.format(record.voteShare) }}</p>
          <button type="button" class="secondary" :disabled="action !== null || savedId === record.id" @click="open(record.id)">
            {{ savedId === record.id ? '当前实验' : '打开实验' }}
          </button>
        </li>
      </ul>
    </section>
  </main>
</template>
