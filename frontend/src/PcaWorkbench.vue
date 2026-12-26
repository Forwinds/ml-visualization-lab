<script setup lang="ts">
import { computed } from 'vue'
import { useVisualExperiment } from './composables/useVisualExperiment'
import ExperimentLayout from './components/ExperimentLayout.vue'
import PcaChart from './components/PcaChart.vue'

const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })
const lab = useVisualExperiment('pca', {
  duration: 700,
})
const { samples, result, selected, progress, busy, addPoint } = lab
const formatMetric = percent.format
const descriptions = computed(() => samples.value.map((_, index) => {
  const output = result.value
  if (!output) return ''
  return output.step === 3 ? `PC1 坐标 ${output.coordinates[index].toFixed(3)}` : `原始坐标 (${samples.value[index].point.x}, ${samples.value[index].point.y})`
}))
const selectedDetails = computed(() => {
  const output = result.value
  const index = selected.value
  if (!output || index === null) return ''
  const { x, y } = samples.value[index].point
  return `中心化坐标 (${(x - output.mean.x).toFixed(3)}, ${(y - output.mean.y).toFixed(3)})`
})
</script>

<template>
  <ExperimentLayout :lab="lab" intro="从计算均值和协方差开始，再找主轴，把二维样本投影到一维。" button="分析一步" metric="第一主成分解释方差比" :metric-from="2"
    :format-metric="formatMetric" :descriptions="descriptions" :selected-details="selectedDetails">
    <template #chart>
      <PcaChart :samples="samples" :result="result" :selected="selected"
        :progress="progress"
        :descriptions="descriptions" :editable="!busy && !result && samples.length < 100"
        @add-point="addPoint" @select-point="selected = $event" />
    </template>
    <template #summary>
      <p v-if="result" class="status-note">
        均值 ({{ result.mean.x.toFixed(3) }}, {{ result.mean.y.toFixed(3) }})，协方差矩阵上三角 {{ result.covariance.xx.toFixed(3) }}、{{ result.covariance.xy.toFixed(3) }}、{{ result.covariance.yy.toFixed(3) }}。
        <template v-if="result.step >= 2 && result.degenerate">两个方向的方差相同，本次选择水平轴作为第一主成分。</template>
      </p>
    </template>
  </ExperimentLayout>
</template>
