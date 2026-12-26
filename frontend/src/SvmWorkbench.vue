<script setup lang="ts">
import { computed, ref } from 'vue'
import { useVisualExperiment } from './composables/useVisualExperiment'
import ExperimentLayout from './components/ExperimentLayout.vue'
import SvmChart from './components/SvmChart.vue'
import { knnLabels } from './components/knnLabels'

const labels = knnLabels.slice(0, 2)
const label = ref(0)
const penalty = ref(2)
const lab = useVisualExperiment('svm', {
  duration: 450,
  label: () => label.value,
  parameters: () => ({ penalty: penalty.value }),
  restore(run) { penalty.value = run.penalty ?? 2 },
  validate(samples) {
    if (new Set(samples.map(sample => sample.label)).size < 2) return '请再放一个不同类别的样本。'
    if (!Number.isFinite(penalty.value) || penalty.value < 0.1 || penalty.value > 10) return 'C 须在 0.1 到 10 之间。'
    return ''
  },
})
const { samples, result, selected, progress, busy, addPoint, previous } = lab
const formatMetric = (metric: number) => metric.toFixed(4)
const descriptions = computed(() => samples.value.map((_, index) => {
  const output = result.value
  if (!output) return ''
  return `预测 ${output.scores[index] >= 0 ? 'B' : 'A'} 类`
}))
const selectedDetails = computed(() => {
  const output = result.value
  const index = selected.value
  if (!output || index === null) return ''
  return `决策值 ${output.scores[index].toFixed(3)}，带符号间隔 ${output.margins[index].toFixed(3)}。`
})
</script>

<template>
  <ExperimentLayout :lab="lab" intro="训练线性软间隔分类器，观察分类边界和两条间隔线。" button="训练一步" metric="优化目标值" completed="已达 200 步"
    :format-metric="formatMetric" :descriptions="descriptions" :selected-details="selectedDetails">
    <template #chart>
      <SvmChart :samples="samples" :result="result" :selected="selected"
        :progress="progress" :previous="previous"
        :descriptions="descriptions" :editable="!busy && !result && samples.length < 100"
        @add-point="addPoint" @select-point="selected = $event" />
    </template>
    <template #parameters>
      <div v-if="!result" class="knn-tools propagation-tools" role="group" aria-label="样本类别">
        <button v-for="item in labels" :key="item.id" class="secondary knn-tool" type="button" :disabled="busy" :aria-pressed="item.id === label" @click="label = item.id">
          <i :style="{ background: item.color }" aria-hidden="true"></i>{{ item.name }}
        </button>
      </div>
      <label class="cluster-field">惩罚参数 C <input v-model.number="penalty" type="number" min="0.1" max="10" step="0.1" :disabled="busy || !!result"></label>
    </template>
    <template #summary>
      <p v-if="result" class="status-note">实线是分类边界，虚线是两条间隔线。圆圈标出间隔上或间隔内的样本，以及被分错的样本。</p>
    </template>
  </ExperimentLayout>
</template>
