<script setup lang="ts">
import { computed, ref } from 'vue'
import { useExperimentHistory } from './api/useExperimentHistory'
import { allowSave, username } from './api/session'
import HistoryScope from './components/HistoryScope.vue'
import {
  getVisualExperiment, listVisualExperiments, saveVisualExperiment, stepVisualExperiment,
  type SamplePoint, type DbscanResult, type SvmResult, type VisualAlgorithm, type VisualRun, type VisualSnapshot,
} from './api/experiments'
import VisualExperimentChart from './components/VisualExperimentChart.vue'
import { useAnimation } from './composables/useAnimation'
import { knnLabels } from './components/knnLabels'

const props = defineProps<{ algorithm: VisualAlgorithm }>()
const { progress, running, start, finish } = useAnimation({ svm: 450, dbscan: 620, pca: 700 }[props.algorithm])
const previousScan = ref<DbscanResult | null>(null)
const previousSvm = ref<SvmResult | null>(null)
const settings = {
  svm: { title: 'SVM 支持向量机', intro: '训练线性软间隔分类器，观察分类边界和两条间隔线。', button: '训练一步', metric: '优化目标值' },
  dbscan: { title: 'DBSCAN 密度聚类', intro: '每步检查一个样本的邻域，观察簇沿着核心点扩展。', button: '聚类一步', metric: '已发现的簇' },
  pca: { title: 'PCA 主成分分析', intro: '从计算均值和协方差开始，再找主轴，把二维样本投影到一维。', button: '分析一步', metric: '第一主成分解释方差比' },
}
const config = computed(() => settings[props.algorithm])
const labels = knnLabels.slice(0, 2)
const samples = ref<VisualRun['samples']>([])
const label = ref(0)
const penalty = ref(2)
const epsilon = ref(0.25)
const minPoints = ref(3)
const snapshot = ref<VisualSnapshot | null>(null)
const result = computed(() => snapshot.value?.result ?? null)
const selected = ref<number | null>(null)
const busy = ref(false)
const {
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas,
} = useExperimentHistory(scope => listVisualExperiments(props.algorithm, scope))
const error = ref('')

const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })
const formatMetric = (metric: number) => props.algorithm === 'pca' ? percent.format(metric) :
  props.algorithm === 'svm' ? metric.toFixed(4) : String(metric)
const problem = computed(() => {
  if (samples.value.length < 2) return '请先在画布上放置至少两个样本点。'
  if (props.algorithm === 'svm') {
    if (new Set(samples.value.map(sample => sample.label)).size < 2) return '请再放一个不同类别的样本。'
    if (!Number.isFinite(penalty.value) || penalty.value < 0.1 || penalty.value > 10) return 'C 须在 0.1 到 10 之间。'
  }
  if (props.algorithm === 'dbscan') {
    if (!Number.isFinite(epsilon.value) || epsilon.value < 0.01 || epsilon.value > 2) return 'ε 须在 0.01 到 2 之间。'
    if (!Number.isInteger(minPoints.value) || minPoints.value < 2 || minPoints.value > samples.value.length) return 'MinPts 须为 2 到样本数之间的整数。'
  }
  return ''
})
const descriptions = computed(() => samples.value.map((_, index) => {
  const output = result.value
  if (!output) return ''
  if ('model' in output) return `预测 ${output.scores[index] >= 0 ? 'B' : 'A'} 类`
  if ('clusters' in output) {
    const kinds = { unvisited: '未访问', noise: '噪声', core: '核心点', border: '边界点' }
    const cluster = output.clusters[index]
    return `${kinds[output.kinds[index]]}${cluster === null ? '' : ` · 簇 ${cluster}`} · ${output.neighbors[index].length} 个邻域点`
  }
  return output.step === 3 ? `PC1 坐标 ${output.coordinates[index].toFixed(3)}` : `原始坐标 (${samples.value[index].point.x}, ${samples.value[index].point.y})`
}))
const selectedDetails = computed(() => {
  const output = result.value
  const index = selected.value
  if (!output || index === null) return ''
  if ('model' in output) return `决策值 ${output.scores[index].toFixed(3)}，带符号间隔 ${output.margins[index].toFixed(3)}。`
  if ('clusters' in output) return `邻域点 ${output.neighbors[index].map(neighbor => `P${neighbor + 1}`).join('、')}`
  const { x, y } = samples.value[index].point
  return `中心化坐标 (${(x - output.mean.x).toFixed(3)}, ${(y - output.mean.y).toFixed(3)})`
})

function addPoint(point: SamplePoint) {
  if (busy.value || result.value || samples.value.length === 100) return
  samples.value.push({ point, label: props.algorithm === 'svm' ? label.value : null })
}

function reset() {
  finish()
  previousScan.value = null
  previousSvm.value = null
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
    if (props.algorithm === 'svm') request.penalty = penalty.value
    if (props.algorithm === 'dbscan') Object.assign(request, { epsilon: epsilon.value, minPoints: minPoints.value })
    const next = await stepVisualExperiment(props.algorithm, request)
    if ('model' in next) {
      previousSvm.value = result.value && 'model' in result.value ? result.value : null
    } else if ('clusters' in next) {
      previousScan.value = result.value && 'clusters' in result.value ? result.value : null
    }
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
    const record = await saveVisualExperiment(props.algorithm, snapshot.value.request, copy ? null : editId.value)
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
    const record = await getVisualExperiment(props.algorithm, id)
    finish()
    previousScan.value = null
    previousSvm.value = null
    snapshot.value = record.snapshot
    const run = record.snapshot.request
    samples.value = run.samples
    penalty.value = run.penalty ?? 2
    epsilon.value = run.epsilon ?? 0.25
    minPoints.value = run.minPoints ?? 3
    selected.value = null
    markOpened(id, source, editing)
    error.value = ''
    if (location.hash === `#${props.algorithm}-history`) location.hash = props.algorithm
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

const canOpen = connectCanvas(props.algorithm, () => busy.value, () => samples.value.length > 0, open)
</script>

<template>
  <main :id="algorithm" class="workspace" :aria-labelledby="`${algorithm}-title`">
    <header class="page-heading"><h1 :id="`${algorithm}-title`">{{ config.title }}</h1><p>{{ config.intro }}</p></header>
    <div class="workbench">
      <section class="panel plot-panel" :aria-labelledby="`${algorithm}-plot`">
        <div class="panel-heading"><h2 :id="`${algorithm}-plot`">实验画布</h2><span class="point-count">{{ samples.length }} 个样本点</span></div>
        <VisualExperimentChart :algorithm="algorithm" :samples="samples" :result="result" :selected="selected"
          :progress="progress" :previous-svm="previousSvm" :previous-scan="previousScan"
          :epsilon="epsilon" :descriptions="descriptions" :editable="!busy && !result && samples.length < 100"
          @add-point="addPoint" @select-point="selected = $event" />
        <p :id="`${algorithm}-plot-hint`" class="chart-hint">
          {{ result ? '悬停预览，点击点或点编号查看详情。' : '点击画布放点，也可以使用方向键和 Enter。最多 100 点。' }}
        </p>
      </section>
      <section class="panel controls" :aria-labelledby="`${algorithm}-controls`">
        <div class="panel-heading"><h2 :id="`${algorithm}-controls`">实验控制</h2>
          <span v-if="result?.finished" class="phase phase-fitting">{{ algorithm === 'svm' ? '已达 200 步' : '已完成' }}</span>
        </div>
        <template v-if="algorithm === 'svm'">
          <div v-if="!result" class="knn-tools propagation-tools" role="group" aria-label="样本类别">
            <button v-for="item in labels" :key="item.id" class="secondary knn-tool" type="button" :disabled="busy" :aria-pressed="item.id === label" @click="label = item.id">
              <i :style="{ background: item.color }" aria-hidden="true"></i>{{ item.name }}
            </button>
          </div>
          <label class="cluster-field">惩罚参数 C <input v-model.number="penalty" type="number" min="0.1" max="10" step="0.1" :disabled="busy || !!result"></label>
        </template>
        <template v-else-if="algorithm === 'dbscan'">
          <label class="cluster-field">邻域半径 ε <input v-model.number="epsilon" type="number" min="0.01" max="2" step="0.01" :disabled="busy || !!result"></label>
          <label class="cluster-field">最少点数 MinPts <input v-model.number="minPoints" type="number" min="2" max="100" :disabled="busy || !!result"></label>
          <p class="status-note">MinPts 包括被检查的点本身。</p>
        </template>
        <p v-if="!result && problem" class="status-note">{{ problem }}</p>
        <dl v-if="result" class="metrics" aria-live="polite">
          <div><dt>步数</dt><dd>{{ result.step }}</dd></div>
          <div v-if="algorithm !== 'pca' || result.step >= 2"><dt>{{ config.metric }}</dt><dd>{{ formatMetric(result.metric) }}</dd></div>
        </dl>
        <p v-if="result && 'covariance' in result" class="status-note">
          均值 ({{ result.mean.x.toFixed(3) }}, {{ result.mean.y.toFixed(3) }})，协方差矩阵上三角 {{ result.covariance.xx.toFixed(3) }}、{{ result.covariance.xy.toFixed(3) }}、{{ result.covariance.yy.toFixed(3) }}。
          <template v-if="result.step >= 2 && result.degenerate">两个方向的方差相同，本次选择水平轴作为第一主成分。</template>
        </p>
        <p v-if="result && 'model' in result" class="status-note">实线是分类边界，虚线是两条间隔线。圆圈标出间隔上或间隔内的样本，以及被分错的样本。</p>
        <p v-if="result && 'clusters' in result" class="status-note">本步检查 P{{ result.current + 1 }}，还有 {{ result.frontier.length }} 个邻居等待扩展。</p>
        <button type="button" :disabled="busy || running || !!problem || !!result?.finished" @click="advance">{{ running ? config.button.replace('一步', '中…') : config.button }}</button>
        <div v-if="!result" class="secondary-actions">
          <button type="button" class="secondary" :disabled="busy || !samples.length" @click="samples.pop()">撤销一点</button>
          <button type="button" class="secondary" :disabled="busy || !samples.length" @click="samples = []; reset()">清空画布</button>
        </div>
        <div v-else class="secondary-actions">
          <button type="button" class="secondary" :disabled="busy" @click="reset">返回选点</button>
          <button type="button" class="secondary" :disabled="busy || savedId !== null" @click="save()">{{ !username ? '登录后保存实验' : editId !== null ? '保存修改' : publicSource !== null ? '保存个人副本' : '保存实验' }}</button>
        </div>
        <div v-if="editId !== null" class="edit-actions">
          <span>{{ savedId === editId ? '已保存' : '正在修改' }}实验 #{{ editId }}</span>
          <button type="button" class="secondary" :disabled="busy" @click="save(true)">另存为新实验</button>
        </div>
        <p v-if="savedId !== null && editId === null" class="status-note" role="status">已保存为个人实验 #{{ savedId }}</p>
        <p v-if="error" class="error-text" role="alert">{{ error }}</p>
        <div v-if="result" class="knn-point-list propagation-point-list" role="group" aria-label="查看样本">
          <button v-for="(_, index) in samples" :key="index" type="button" class="secondary knn-point"
            :aria-pressed="selected === index" :class="{ 'knn-point-active': selected === index }" @click="selected = index">P{{ index + 1 }}</button>
        </div>
        <div v-if="selected !== null" class="knn-result visual-details" aria-live="polite">
          <p class="prediction"><span>P{{ selected + 1 }}</span><strong>{{ descriptions[selected] }}</strong></p>
          <p class="status-note">{{ selectedDetails }}</p>
        </div>
      </section>
    </div>
    <section :id="`${algorithm}-history`" class="panel history" :aria-labelledby="`${algorithm}-history-heading`">
      <div class="panel-heading"><h2 :id="`${algorithm}-history-heading`">实验历史</h2><span class="point-count">最近 50 条</span></div>
      <HistoryScope v-model="historyScope" :disabled="busy" />
      <div v-if="historyError" class="history-retry"><p class="error-text" role="alert">{{ historyError }}</p><button type="button" class="secondary" @click="refreshHistory">重新读取</button></div>
      <p v-else-if="historyLoading" class="status-note" role="status">正在读取实验记录…</p>
      <p v-else-if="!history.length" class="status-note">{{ historyScope === 'public' ? '该算法暂无公开实验。' : '还没有个人记录，运行后点击「保存实验」即可保留进度。' }}</p>
      <ul v-if="history.length" class="history-list">
        <li v-for="record in history" :key="record.id">
          <div><strong>实验 #{{ record.id }}</strong> <time :datetime="record.createdAt">{{ date.format(new Date(record.createdAt)) }}</time></div>
          <p>第 {{ record.step }} 步<template v-if="algorithm !== 'pca' || record.step >= 2"> · {{ config.metric }} {{ formatMetric(record.metricValue) }}</template></p>
          <button type="button" class="secondary" :disabled="busy || savedId === record.id" @click="open(record.id)">{{ savedId === record.id ? '当前实验' : '打开实验' }}</button>
        </li>
      </ul>
    </section>
  </main>
</template>
