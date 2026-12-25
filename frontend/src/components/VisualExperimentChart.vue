<script setup lang="ts">
import { computed } from 'vue'
import type { SamplePoint, VisualAlgorithm, VisualResult, VisualRun } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { knnLabels } from './knnLabels'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{ algorithm: VisualAlgorithm; samples: VisualRun['samples']; result: VisualResult | null;
  selected: number | null; editable: boolean; epsilon: number; descriptions: string[] }>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; selectPoint: [index: number] }>()
const points = computed(() => props.samples.map(sample => sample.point))
const colors = computed(() => props.samples.map((sample, index) => {
  if (props.algorithm === 'svm') return knnLabels[sample.label ?? 0].color
  if (props.result && 'clusters' in props.result) {
    const cluster = props.result.clusters[index]
    if (cluster !== null) {
      return cluster <= knnLabels.length ? knnLabels[cluster - 1].color : `hsl(${cluster * 137.508} 56% 39%)`
    }
    return props.result.kinds[index] === 'noise' ? '#303b42' : '#97a5a2'
  }
  return '#64817a'
}))

const draw: PlotOverlay = (context, x, y) => {
  const result = props.result
  if (!result) return
  const ring = (point: SamplePoint, radius: number) => {
    context.beginPath()
    context.arc(x(point.x), y(point.y), radius, 0, Math.PI * 2)
    context.stroke()
  }
  if ('model' in result) {
    const { wx, wy, bias } = result.model
    const norm = Math.hypot(wx, wy)
    if (norm > 1e-12) {
      for (const level of [-1, 0, 1]) {
        const distance = (level - bias) / norm
        if (Math.abs(distance) > Math.SQRT2) continue
        const cx = distance * wx / norm
        const cy = distance * wy / norm
        const dx = 3 * wy / norm
        const dy = -3 * wx / norm
        context.strokeStyle = level === 0 ? '#243c45' : '#698078'
        context.lineWidth = level === 0 ? 2.2 : 1.4
        context.setLineDash(level === 0 ? [] : [6, 4])
        segment(context, x(cx - dx), y(cy - dy), x(cx + dx), y(cy + dy))
      }
      context.setLineDash([])
    }
    result.margins.forEach((margin, index) => {
      if (margin > 1 + 1e-9) return
      context.strokeStyle = colors.value[index]
      context.lineWidth = 1.3
      ring(points.value[index], 7.5)
    })
  } else if ('clusters' in result) {
    context.lineWidth = 1.3
    context.strokeStyle = '#426967'
    for (const index of result.frontier) ring(points.value[index], 7.5)
    ring(points.value[result.current], 10)
    const point = props.selected === null ? null : points.value[props.selected]
    if (point) {
      context.beginPath()
      context.ellipse(x(point.x), y(point.y), Math.abs(x(props.epsilon) - x(0)), Math.abs(y(props.epsilon) - y(0)), 0, 0, Math.PI * 2)
      context.setLineDash([5, 4])
      context.stroke()
      context.setLineDash([])
    }
  } else {
    const { mean, axis } = result
    context.strokeStyle = '#233e46'
    if (result.step >= 2) {
      context.lineWidth = 2
      segment(context, x(mean.x - 3 * axis.x), y(mean.y - 3 * axis.y), x(mean.x + 3 * axis.x), y(mean.y + 3 * axis.y))
      context.strokeStyle = '#9baca6'
      context.lineWidth = 1
      context.setLineDash([5, 4])
      segment(context, x(mean.x - 3 * axis.y), y(mean.y + 3 * axis.x), x(mean.x + 3 * axis.y), y(mean.y - 3 * axis.x))
      if (result.step === 3) {
        result.coordinates.forEach((coordinate, index) => {
          const point = points.value[index]
          const projection = { x: mean.x + coordinate * axis.x, y: mean.y + coordinate * axis.y }
          context.strokeStyle = index === props.selected ? '#1d6154' : '#9baca6'
          context.setLineDash([3, 3])
          segment(context, x(point.x), y(point.y), x(projection.x), y(projection.y))
          context.setLineDash([])
          ring(projection, 3)
        })
      }
      context.setLineDash([])
    }
    context.strokeStyle = '#233e46'
    context.lineWidth = 2
    ring(mean, 5)
  }
  if (props.selected !== null) {
    context.strokeStyle = '#233e46'
    context.lineWidth = 2.1
    ring(points.value[props.selected], 11)
  }
}
</script>

<template>
  <CoordinatePlot :points="points" :colors="colors" :overlay="draw" :editable="editable"
    :markers="result ? points : undefined" :select-markers="result !== null"
    :description="`算法画布，有 ${points.length} 个样本点`" :instructions-id="`${algorithm}-plot-hint`"
    @add-point="emit('addPoint', $event)" @select-marker="emit('selectPoint', $event)">
    <template #marker-tooltip="{ marker }">
      <div v-if="algorithm === 'dbscan'" class="density-hover" aria-hidden="true"
        :style="{ left: `${marker.x}px`, top: `${marker.y}px`, width: `${epsilon * marker.plotWidth}px`, height: `${epsilon * marker.plotHeight}px` }" />
      <div role="tooltip" class="plot-tooltip" :class="{ 'plot-tooltip-below': marker.y < 58 }"
        :style="{ left: `clamp(90px, ${marker.x}px, calc(100% - 90px))`, top: `${marker.y}px` }">
        P{{ marker.index + 1 }} · {{ descriptions[marker.index] }}
      </div>
    </template>
    <figcaption class="legend">
      <template v-if="algorithm === 'svm'">
        <span v-for="label in knnLabels.slice(0, 2)" :key="label.id"><i class="sample-key" :style="{ background: label.color }" aria-hidden="true"></i>{{ label.name }}</span>
        <span v-if="result"><i class="previous-key" aria-hidden="true"></i>间隔边界</span>
      </template>
      <template v-else-if="algorithm === 'dbscan'">
        <span><i class="sample-key" style="background:#97a5a2" aria-hidden="true"></i>未访问</span>
        <span v-if="result"><i class="sample-key" style="background:#303b42" aria-hidden="true"></i>噪声</span>
        <span v-if="result"><i class="cluster-key" aria-hidden="true"></i>本步检查点或待检查点</span>
      </template>
      <template v-else>
        <span><i class="sample-key" aria-hidden="true"></i>原始样本</span>
        <span v-if="result && result.step >= 2"><i class="line-key tree-cut-key" aria-hidden="true"></i>第一主成分</span>
      </template>
    </figcaption>
  </CoordinatePlot>
</template>
