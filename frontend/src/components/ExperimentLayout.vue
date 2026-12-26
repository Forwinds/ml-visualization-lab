<script setup lang="ts">
import { username } from '../api/session'
import { algorithms } from '../algorithms'
import type { useVisualExperiment } from '../composables/useVisualExperiment'
import HistoryScope from './HistoryScope.vue'

const props = defineProps<{
  lab: ReturnType<typeof useVisualExperiment>
  intro: string
  button: string
  metric: string
  formatMetric: (value: number) => string
  completed?: string
  metricFrom?: number
  descriptions: string[]
  selectedDetails: string
}>()
const {
  algorithm, samples, selected, busy, running, result, problem, error, advance, save, reset, open,
  historyScope, history, historyLoading, historyError, savedId, publicSource, refreshHistory, editId,
} = props.lab
const title = algorithms.find(item => item.id === algorithm)?.title
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
</script>

<template>
  <main :id="algorithm" class="workspace" :aria-labelledby="`${algorithm}-title`">
    <header class="page-heading"><h1 :id="`${algorithm}-title`">{{ title }}</h1><p>{{ intro }}</p></header>
    <div class="workbench">
      <section class="panel plot-panel" :aria-labelledby="`${algorithm}-plot`">
        <div class="panel-heading"><h2 :id="`${algorithm}-plot`">实验画布</h2><span class="point-count">{{ samples.length }} 个样本点</span></div>
        <slot name="chart" />
        <p :id="`${algorithm}-plot-hint`" class="chart-hint">
          {{ result ? '悬停预览，点击点或点编号查看详情。' : '点击画布放点，也可以使用方向键和 Enter。最多 100 点。' }}
        </p>
      </section>
      <section class="panel controls" :aria-labelledby="`${algorithm}-controls`">
        <div class="panel-heading"><h2 :id="`${algorithm}-controls`">实验控制</h2>
          <span v-if="result?.finished" class="phase phase-fitting">{{ completed ?? '已完成' }}</span>
        </div>
        <slot name="parameters" />
        <p v-if="!result && problem" class="status-note">{{ problem }}</p>
        <dl v-if="result" class="metrics" aria-live="polite">
          <div><dt>步数</dt><dd>{{ result.step }}</dd></div>
          <div v-if="result.step >= (metricFrom ?? 1)"><dt>{{ metric }}</dt><dd>{{ formatMetric(result.metric) }}</dd></div>
        </dl>
        <slot name="summary" />
        <button type="button" :disabled="busy || running || !!problem || !!result?.finished" @click="advance">{{ running ? button.replace('一步', '中…') : button }}</button>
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
          <p>第 {{ record.step }} 步<template v-if="record.step >= (metricFrom ?? 1)"> · {{ metric }} {{ formatMetric(record.metricValue) }}</template></p>
          <button type="button" class="secondary" :disabled="busy || savedId === record.id" @click="open(record.id)">{{ savedId === record.id ? '当前实验' : '打开实验' }}</button>
        </li>
      </ul>
    </section>
  </main>
</template>
