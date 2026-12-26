<script setup lang="ts">
import { useAnimation } from '../composables/useAnimation'
import { computed, watch } from 'vue'
import type { DbscanResult, SamplePoint, SvmResult, VisualAlgorithm, VisualResult, VisualRun } from '../api/experiments'
import { blend, boundaryFrame, lerp, phase, popIn } from '../utils/animation'
import CoordinatePlot from './CoordinatePlot.vue'
import { knnLabels } from './knnLabels'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{ algorithm: VisualAlgorithm; samples: VisualRun['samples']; result: VisualResult | null;
  progress: number; previousSvm: SvmResult | null; previousScan: DbscanResult | null
  selected: number | null; editable: boolean; epsilon: number; descriptions: string[] }>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; selectPoint: [index: number] }>()
const points = computed(() => props.samples.map(sample => sample.point))
const selection = useAnimation(230)
watch(() => props.selected, id => id === null ? selection.finish() : selection.start())

function clusterColor(result: DbscanResult | null, index: number) {
  const cluster = result?.clusters[index]
  if (cluster != null) {
    return cluster <= knnLabels.length ? knnLabels[cluster - 1].color : `hsl(${cluster * 137.508} 56% 39%)`
  }
  return result?.kinds[index] === 'noise' ? '#303b42' : '#97a5a2'
}

const colors = computed(() => props.samples.map((sample, index) => {
  if (props.algorithm === 'svm') return knnLabels[sample.label ?? 0].color
  if (props.algorithm === 'dbscan') {
    const scan = props.result && 'clusters' in props.result ? props.result : null
    return blend(clusterColor(props.previousScan, index), clusterColor(scan, index), phase(props.progress, 0.56, 1))
  }
  return props.result?.step === 3 ? blend('#64817a', '#abbdbb', props.progress) : '#64817a'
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
    const { wx, wy, bias, opacity } = boundaryFrame(props.previousSvm?.model ?? null, result.model, props.progress)
    context.globalAlpha = opacity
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
      const before = props.previousSvm?.margins[index] ?? Infinity
      const alpha = lerp(before <= 1 + 1e-9 ? 1 : 0, margin <= 1 + 1e-9 ? 1 : 0, props.progress)
      if (!alpha) return
      context.globalAlpha = alpha
      context.strokeStyle = colors.value[index]
      context.lineWidth = 1.3
      ring(points.value[index], 5 + 2.5 * alpha)
    })
    context.globalAlpha = 1
  } else if ('clusters' in result) {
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
  } else {
    const { mean, axis } = result
    context.strokeStyle = '#233e46'
    if (result.step >= 2) {
      const length = result.step === 2 ? 3 * props.progress : 3
      context.lineWidth = 2
      segment(context, x(mean.x - length * axis.x), y(mean.y - length * axis.y), x(mean.x + length * axis.x), y(mean.y + length * axis.y))
      context.strokeStyle = '#9baca6'
      context.lineWidth = 1
      context.setLineDash([5, 4])
      segment(context, x(mean.x - length * axis.y), y(mean.y + length * axis.x), x(mean.x + length * axis.y), y(mean.y - length * axis.x))
      if (result.step === 3) {
        const t = props.progress * props.progress * (3 - 2 * props.progress)
        result.coordinates.forEach((coordinate, index) => {
          const point = points.value[index]
          const projection = {
            x: lerp(point.x, mean.x + coordinate * axis.x, t),
            y: lerp(point.y, mean.y + coordinate * axis.y, t),
          }
          context.strokeStyle = index === props.selected ? '#1d6154' : '#9baca6'
          context.setLineDash([3, 3])
          segment(context, x(point.x), y(point.y), x(projection.x), y(projection.y))
          context.setLineDash([])
          context.strokeStyle = '#11675f'
          context.lineWidth = 1.6
          ring(projection, 4)
          context.fillStyle = '#ffffff'
          context.fill()
          context.lineWidth = 1
        })
      }
      context.setLineDash([])
    }
    context.strokeStyle = '#233e46'
    context.lineWidth = 2
    ring(mean, result.step === 1 ? 5 * Math.max(0, popIn(props.progress)) : 5)
  }
  if (props.selected !== null) {
    context.strokeStyle = '#233e46'
    context.lineWidth = 2.1
    ring(points.value[props.selected], 6 + 5 * popIn(selection.progress.value))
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
