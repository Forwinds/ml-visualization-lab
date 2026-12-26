<script setup lang="ts">
import { computed } from 'vue'
import type { SamplePoint, DbscanResult, VisualRun } from '../api/experiments'
import { blend, phase } from '../utils/animation'
import SamplePlot from './SamplePlot.vue'
import { knnLabels } from './knnLabels'
import { type PlotOverlay } from './plot'

const props = defineProps<{
  samples: VisualRun['samples']
  result: DbscanResult | null
  previous: DbscanResult | null
  epsilon: number
  progress: number
  selected: number | null
  editable: boolean
  descriptions: string[]
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; selectPoint: [index: number] }>()
const points = computed(() => props.samples.map(sample => sample.point))
function clusterColor(result: DbscanResult | null, index: number) {
  const cluster = result?.clusters[index]
  if (cluster != null) {
    return cluster <= knnLabels.length ? knnLabels[cluster - 1].color : `hsl(${cluster * 137.508} 56% 39%)`
  }
  return result?.kinds[index] === 'noise' ? '#303b42' : '#97a5a2'
}

const colors = computed(() => points.value.map((_, index) =>
  blend(clusterColor(props.previous, index), clusterColor(props.result, index), phase(props.progress, 0.56, 1)),
))

const draw: PlotOverlay = (context, x, y) => {
  const result = props.result
  if (!result) return
  const ring = (point: SamplePoint, radius: number) => {
    context.beginPath()
    context.arc(x(point.x), y(point.y), radius, 0, Math.PI * 2)
    context.stroke()
  }
  context.lineWidth = 1.3
  context.strokeStyle = '#426967'
  const current = points.value[result.current]
  const radiusX = Math.abs(x(props.epsilon) - x(0))
  const radiusY = Math.abs(y(props.epsilon) - y(0))
  if (props.progress < 1) {
    context.save()
    const scan = phase(props.progress, 0, 0.7)
    const fade = 1 - phase(props.progress, 0.7, 1)
    context.beginPath()
    context.ellipse(x(current.x), y(current.y), radiusX * scan, radiusY * scan, 0, 0, Math.PI * 2)
    context.globalAlpha = 0.1 * fade
    context.fillStyle = '#218f9a'
    context.fill()
    context.globalAlpha = 0.85 * fade
    context.strokeStyle = '#087c83'
    context.stroke()
    for (const index of result.neighbors[result.current]) {
      const neighbor = points.value[index]
      if (index !== result.current && Math.hypot(neighbor.x - current.x, neighbor.y - current.y) <= scan * props.epsilon + 1e-10) {
        ring(neighbor, 8)
      }
    }
    context.restore()
  }
  context.globalAlpha = phase(props.progress, 0.6, 1)
  for (const index of result.frontier) ring(points.value[index], 7.5)
  context.globalAlpha = 1
  ring(current, 10)
  const point = props.selected === null ? null : points.value[props.selected]
  if (point) {
    context.beginPath()
    context.ellipse(x(point.x), y(point.y), radiusX, radiusY, 0, 0, Math.PI * 2)
    context.setLineDash([5, 4])
    context.stroke()
    context.setLineDash([])
  }
}
</script>

<template>
  <SamplePlot :points="points" :colors="colors" :overlay="draw" :editable="editable"
    :inspectable="result !== null" :selected="selected" :descriptions="descriptions"
    instructions-id="dbscan-plot-hint" @add-point="emit('addPoint', $event)" @select-point="emit('selectPoint', $event)">
    <template #hover="{ marker }">
      <div class="density-hover" aria-hidden="true"
        :style="{ left: `${marker.x}px`, top: `${marker.y}px`, width: `${epsilon * marker.plotWidth}px`, height: `${epsilon * marker.plotHeight}px` }" />
    </template>
    <span><i class="sample-key" style="background:#97a5a2" aria-hidden="true"></i>未访问</span>
    <span v-if="result"><i class="sample-key" style="background:#303b42" aria-hidden="true"></i>噪声</span>
    <span v-if="result"><i class="cluster-key" aria-hidden="true"></i>本步检查点或待检查点</span>
  </SamplePlot>
</template>
