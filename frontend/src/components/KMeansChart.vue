<script setup lang="ts">
import { computed } from 'vue'
import type { SamplePoint } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { segment, type PlotOverlay } from './plot'
import { easeOut, lerp } from '../utils/animation'

const props = defineProps<{
  points: SamplePoint[]
  centers: SamplePoint[]
  previousCenters: SamplePoint[]
  assignments: number[]
  previousAssignments: number[]
  progress: number
  converged: boolean
  editable: boolean
  selectingCenters: boolean
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint] }>()
const palette = ['#087c69', '#ac4e32', '#3a65b3', '#8757a4', '#8a6519', '#aa3c73']
// The first 250 ms show assignment, the next 500 ms move the centroids.
const colorProgress = computed(() => easeOut(Math.min(1, props.progress * 3)))
const centerProgress = computed(() => Math.max(0, (props.progress * 3 - 1) / 2))
const colors = computed(() => props.assignments.map((cluster, index) => {
  const to = palette[cluster]
  const from = palette[props.previousAssignments[index]] ?? '#385973'
  if (colorProgress.value === 1 || from === to) return to
  const rgb = [1, 3, 5].map(i => Math.round(lerp(
    parseInt(from.slice(i, i + 2), 16), parseInt(to.slice(i, i + 2), 16), colorProgress.value,
  )))
  return `rgb(${rgb.join(',')})`
}))
const populations = computed(() => props.centers.map((_, cluster) => (
  props.assignments.filter(assignment => assignment === cluster).length
)))

const drawClusters: PlotOverlay = (context, x, y) => {
  props.centers.forEach((center, index) => {
    const previous = props.previousCenters[index]
    const t = easeOut(centerProgress.value)
    const cx = x(previous && t < 1 ? lerp(previous.x, center.x, t) : center.x)
    const cy = y(previous && t < 1 ? lerp(previous.y, center.y, t) : center.y)
    context.strokeStyle = palette[index]
    if (previous && !props.converged && t > 0) {
      context.beginPath()
      context.arc(x(previous.x), y(previous.y), 5, 0, Math.PI * 2)
      context.globalAlpha = 0.45
      context.stroke()
      context.globalAlpha = 1
      context.setLineDash([4, 4])
      segment(context, x(previous.x), y(previous.y), cx, cy)
      context.setLineDash([])
    }
    if (props.converged && centerProgress.value > 0 && centerProgress.value < 1) {
      context.beginPath()
      context.arc(cx, cy, 10 + 17 * centerProgress.value, 0, Math.PI * 2)
      context.globalAlpha = 1 - centerProgress.value
      context.stroke()
      context.globalAlpha = 1
    }
    context.beginPath()
    context.arc(cx, cy, 9, 0, Math.PI * 2)
    context.fillStyle = '#fff'
    context.fill()
    context.lineWidth = 2.5
    context.stroke()
    context.lineWidth = 1
  })
}
</script>

<template>
  <CoordinatePlot
    :points="points"
    :colors="colors"
    :overlay="drawClusters"
    :editable="editable"
    :description="`K-means 坐标图，有 ${points.length} 个样本点和 ${centers.length} 个簇中心`"
    :cursor-label="selectingCenters ? '簇中心坐标' : '样本点坐标'"
    instructions-id="cluster-plot-instructions"
    @add-point="emit('addPoint', $event)"
  >
    <figcaption v-if="centers.length" class="legend cluster-legend">
      <span v-for="(_, index) in centers" :key="index">
        <i class="cluster-key" :style="{ borderColor: palette[index] }" aria-hidden="true"></i>
        簇 {{ index + 1 }}<template v-if="assignments.length"> · {{ populations[index] }} 个点</template>
      </span>
    </figcaption>
  </CoordinatePlot>
</template>
