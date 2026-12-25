<script setup lang="ts">
import { computed } from 'vue'
import type { SamplePoint } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{
  points: SamplePoint[]
  centers: SamplePoint[]
  previousCenters: SamplePoint[]
  assignments: number[]
  editable: boolean
  selectingCenters: boolean
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint] }>()
const palette = ['#087c69', '#ac4e32', '#3a65b3', '#8757a4', '#8a6519', '#aa3c73']
const colors = computed(() => props.assignments.map(cluster => palette[cluster]))
const populations = computed(() => props.centers.map((_, cluster) => (
  props.assignments.filter(assignment => assignment === cluster).length
)))

const drawClusters: PlotOverlay = (context, x, y) => {
  props.centers.forEach((center, index) => {
    const previous = props.previousCenters[index]
    const cx = x(center.x)
    const cy = y(center.y)
    context.strokeStyle = palette[index]
    if (previous) {
      context.setLineDash([4, 4])
      segment(context, x(previous.x), y(previous.y), cx, cy)
      context.setLineDash([])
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
