<script setup lang="ts">
import { computed, ref } from 'vue'
import { useVisualExperiment } from './composables/useVisualExperiment'
import ExperimentLayout from './components/ExperimentLayout.vue'
import DbscanChart from './components/DbscanChart.vue'

const epsilon = ref(0.25)
const minPoints = ref(3)
const lab = useVisualExperiment('dbscan', {
  duration: 620,
  parameters: () => ({ epsilon: epsilon.value, minPoints: minPoints.value }),
  restore(run) {
    epsilon.value = run.epsilon ?? 0.25
    minPoints.value = run.minPoints ?? 3
  },
  validate(samples) {
    if (!Number.isFinite(epsilon.value) || epsilon.value < 0.01 || epsilon.value > 2) return 'ε 须在 0.01 到 2 之间。'
    if (!Number.isInteger(minPoints.value) || minPoints.value < 2 || minPoints.value > samples.length) return 'MinPts 须为 2 到样本数之间的整数。'
    return ''
  },
})
const { samples, result, selected, progress, busy, addPoint, previous } = lab
const formatMetric = String
const descriptions = computed(() => samples.value.map((_, index) => {
  const output = result.value
  if (!output) return ''
  const kinds = { unvisited: '未访问', noise: '噪声', core: '核心点', border: '边界点' }
  const cluster = output.clusters[index]
  return `${kinds[output.kinds[index]]}${cluster === null ? '' : ` · 簇 ${cluster}`} · ${output.neighbors[index].length} 个邻域点`
}))
const selectedDetails = computed(() => {
  const output = result.value
  const index = selected.value
  if (!output || index === null) return ''
  return `邻域点 ${output.neighbors[index].map(neighbor => `P${neighbor + 1}`).join('、')}`
})
</script>

<template>
  <ExperimentLayout :lab="lab" intro="每步检查一个样本的邻域，观察簇沿着核心点扩展。" button="聚类一步" metric="已发现的簇"
    :format-metric="formatMetric" :descriptions="descriptions" :selected-details="selectedDetails">
    <template #chart>
      <DbscanChart :samples="samples" :result="result" :selected="selected"
        :progress="progress" :previous="previous"
        :epsilon="epsilon" :descriptions="descriptions" :editable="!busy && !result && samples.length < 100"
        @add-point="addPoint" @select-point="selected = $event" />
    </template>
    <template #parameters>
      <label class="cluster-field">邻域半径 ε <input v-model.number="epsilon" type="number" min="0.01" max="2" step="0.01" :disabled="busy || !!result"></label>
      <label class="cluster-field">最少点数 MinPts <input v-model.number="minPoints" type="number" min="2" max="100" :disabled="busy || !!result"></label>
      <p class="status-note">MinPts 包括被检查的点本身。</p>
    </template>
    <template #summary>
      <p v-if="result" class="status-note">本步检查 P{{ result.current + 1 }}，还有 {{ result.frontier.length }} 个邻居等待扩展。</p>
    </template>
  </ExperimentLayout>
</template>
