<script setup lang="ts">
import { computed, ref } from 'vue'
import { useExperimentHistory } from './api/useExperimentHistory'
import { allowSave, username } from './api/session'
import HistoryScope from './components/HistoryScope.vue'
import {
  clusterOneStep, getClusterExperiment, listClusterExperiments, saveClusterExperiment,
  type ClusterSnapshot, type SamplePoint,
} from './api/experiments'
import KMeansChart from './components/KMeansChart.vue'
import { useAnimation } from './composables/useAnimation'

const { progress, running, start, finish } = useAnimation(750)
const previousAssignments = ref<number[]>([])
const clusterCounts = [2, 3, 4, 5, 6]
const maxPoints = 100
const points = ref<SamplePoint[]>([])
const centers = ref<SamplePoint[]>([])
const k = ref(2)
const phase = ref<'samples' | 'centers' | 'running'>('samples')
const result = ref<ClusterSnapshot | null>(null)
const {
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, markSaved, markOpened, editId, connectCanvas,
} = useExperimentHistory(listClusterExperiments)
const action = ref<'step' | 'save' | 'open' | null>(null)
const error = ref('')
const workspace = ref<HTMLElement | null>(null)
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const editable = computed(() => !action.value && (
  (phase.value === 'samples' && points.value.length < maxPoints)
  || (phase.value === 'centers' && centers.value.length < k.value)
))
const phaseLabel = computed(() => {
  if (phase.value === 'samples') return '选择样本'
  if (phase.value === 'centers') return '放置中心'
  return result.value?.converged ? '已收敛' : '逐步聚类'
})

function selectPoint(point: SamplePoint) {
  if (!editable.value) return
  error.value = ''
  if (phase.value === 'samples') {
    points.value.push(point)
    return
  }
  if (centers.value.some(center => center.x === point.x && center.y === point.y)) {
    error.value = '请把这个中心放在不同的位置。'
    return
  }
  centers.value.push(point)
}

function resetToSamples() {
  finish()
  previousAssignments.value = []
  phase.value = 'samples'
  centers.value = []
  result.value = null
  publicSource.value = null
  savedId.value = null
  error.value = ''
}

function startClustering() {
  if (centers.value.length !== k.value) return
  error.value = ''
  phase.value = 'running'
}

async function advance() {
  if (phase.value !== 'running' || action.value || running.value || result.value?.converged) return
  action.value = 'step'
  error.value = ''
  try {
    const before = centers.value
    const next = await clusterOneStep(points.value, before)
    previousAssignments.value = result.value?.assignments ?? []
    result.value = {
      ...next, points: points.value, previousCenters: before, step: (result.value?.step ?? 0) + 1,
    }
    centers.value = next.centers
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
  if (!result.value || action.value || (!copy && savedId.value !== null)) return
  action.value = 'save'
  error.value = ''
  try {
    const record = await saveClusterExperiment(result.value, copy ? null : editId.value)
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
    const { snapshot } = await getClusterExperiment(id)
    finish()
    previousAssignments.value = []
    points.value = snapshot.points
    centers.value = snapshot.centers
    k.value = snapshot.centers.length
    result.value = snapshot
    markOpened(id, source, editing)
    phase.value = 'running'
    error.value = ''
    if (window.location.hash.startsWith('#k-means')) {
      window.location.hash = 'k-means'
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
const canOpen = connectCanvas('k-means', () => action.value !== null, () => points.value.length > 0 || centers.value.length > 0, open)
</script>

<template>
  <main id="k-means" ref="workspace" class="workspace" tabindex="-1" aria-labelledby="k-means-title">
    <header class="page-heading">
      <h1 id="k-means-title">K-means 聚类</h1>
      <p>放置样本和初始簇中心，观察样本归组和中心移动。</p>
    </header>

    <div class="workbench">
      <section class="panel plot-panel" aria-labelledby="cluster-plot-heading">
        <div class="panel-heading">
          <h2 id="cluster-plot-heading">实验画布</h2>
          <span class="point-count sample-count">{{ points.length }} 个样本点</span>
        </div>
        <KMeansChart
          :points="points"
          :centers="centers"
          :progress="progress"
          :converged="!!result?.converged"
          :previous-assignments="previousAssignments"
          :previous-centers="result?.previousCenters ?? []"
          :assignments="result?.assignments ?? []"
          :editable="editable"
          :selecting-centers="phase === 'centers'"
          @add-point="selectPoint"
        />
        <p id="cluster-plot-instructions" class="chart-hint">
          <template v-if="phase === 'samples'">点击画布添加样本，或用方向键和 Enter 选点。</template>
          <template v-else-if="phase === 'centers'">在不同位置放置 {{ k }} 个初始中心。</template>
          <template v-else>圆环是簇中心。颜色表示样本归属，虚线表示中心这一步的移动。</template>
        </p>
      </section>

      <section class="panel controls" aria-labelledby="cluster-controls-heading">
        <div class="panel-heading">
          <h2 id="cluster-controls-heading">实验控制</h2>
          <span class="phase" :class="{ 'phase-fitting': phase === 'running' }">{{ phaseLabel }}</span>
        </div>
        <template v-if="phase === 'samples'">
          <div class="cluster-field">
            <label for="cluster-count">簇数 K</label>
            <select id="cluster-count" v-model.number="k" :disabled="action !== null">
              <option v-for="count in clusterCounts" :key="count" :value="count">{{ count }}</option>
            </select>
          </div>
          <p class="status-note">至少添加 {{ k }} 个样本点，再选择初始中心。最多可放 100 个样本。</p>
          <button type="button" :disabled="points.length < k || action !== null" @click="phase = 'centers'; error = ''">选择初始中心</button>
          <div class="secondary-actions">
            <button type="button" class="secondary" :disabled="!points.length || action !== null" @click="points.pop()">撤销一点</button>
            <button type="button" class="secondary" :disabled="!points.length || action !== null" @click="points = []">清空点集</button>
          </div>
        </template>
        <template v-else-if="phase === 'centers'">
          <p class="status-note">已放置 {{ centers.length }} / {{ k }} 个初始中心。</p>
          <button type="button" :disabled="centers.length < k || action !== null" @click="startClustering">开始聚类</button>
          <div class="secondary-actions">
            <button type="button" class="secondary" :disabled="!centers.length || action !== null" @click="centers.pop(); error = ''">撤销中心</button>
            <button type="button" class="secondary" :disabled="action !== null" @click="resetToSamples">返回选点</button>
          </div>
        </template>
        <template v-else>
          <dl class="metrics" aria-live="polite">
            <div><dt>迭代次数</dt><dd>{{ result?.step ?? 0 }}</dd></div>
            <div><dt>簇内平方和</dt><dd>{{ result?.inertia.toFixed(4) ?? '—' }}</dd></div>
          </dl>
          <p class="status-note">
            {{ result?.converged ? '簇中心已基本保持不变，可以保存结果。' : '每一步先把样本分给最近的中心，再重新计算各簇中心。' }}
          </p>
          <button type="button" :disabled="action !== null || running || result?.converged" @click="advance">
            {{ action === 'step' ? '计算中…' : progress < 1/3 ? '分配样本…' : running && !result?.converged ? '移动中心…' : '迭代一步' }}
          </button>
          <div class="secondary-actions">
            <button type="button" class="secondary" :disabled="action !== null" @click="resetToSamples">重新选点</button>
            <button type="button" class="secondary" :disabled="!result || action !== null || savedId !== null" @click="save()">
              {{ action === 'save' ? '保存中…' : !username ? '登录后保存实验' : editId !== null ? '保存修改' : publicSource !== null ? '保存个人副本' : '保存实验' }}
            </button>
          </div>
          <div v-if="editId !== null" class="edit-actions">
            <span>{{ savedId === editId ? '已保存' : '正在修改' }}实验 #{{ editId }}</span>
            <button type="button" class="secondary" :disabled="action !== null" @click="save(true)">另存为新实验</button>
          </div>
          <p v-if="savedId !== null && editId === null" class="status-note" role="status">已保存为个人实验 #{{ savedId }}</p>
        </template>
        <p v-if="error" class="error-text" role="alert">{{ error }}</p>
      </section>
    </div>

    <section id="k-means-history" class="panel history" aria-labelledby="cluster-history-heading">
      <div class="panel-heading">
        <h2 id="cluster-history-heading">实验历史</h2>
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
          <p>第 {{ record.step }} 步 · 簇内平方和 {{ record.inertia.toFixed(4) }}</p>
          <button type="button" class="secondary" :disabled="action !== null || savedId === record.id" @click="open(record.id)">
            {{ savedId === record.id ? '当前实验' : '打开实验' }}
          </button>
        </li>
      </ul>
    </section>
  </main>
</template>
