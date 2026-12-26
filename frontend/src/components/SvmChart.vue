<script setup lang="ts">
import { computed } from 'vue'
import type { SamplePoint, SvmResult, VisualRun } from '../api/experiments'
import { boundaryFrame, lerp } from '../utils/animation'
import SamplePlot from './SamplePlot.vue'
import { knnLabels } from './knnLabels'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{
  samples: VisualRun['samples']
  result: SvmResult | null
  previous: SvmResult | null
  progress: number
  selected: number | null
  editable: boolean
  descriptions: string[]
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; selectPoint: [index: number] }>()
const points = computed(() => props.samples.map(sample => sample.point))
const colors = computed(() => props.samples.map(sample => knnLabels[sample.label ?? 0].color))

const draw: PlotOverlay = (context, x, y) => {
  const result = props.result
  if (!result) return
  const ring = (point: SamplePoint, radius: number) => {
    context.beginPath()
    context.arc(x(point.x), y(point.y), radius, 0, Math.PI * 2)
    context.stroke()
  }
  const { wx, wy, bias, opacity } = boundaryFrame(props.previous?.model ?? null, result.model, props.progress)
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
    const before = props.previous?.margins[index] ?? Infinity
    const alpha = lerp(before <= 1 + 1e-9 ? 1 : 0, margin <= 1 + 1e-9 ? 1 : 0, props.progress)
    if (!alpha) return
    context.globalAlpha = alpha
    context.strokeStyle = colors.value[index]
    context.lineWidth = 1.3
    ring(points.value[index], 5 + 2.5 * alpha)
  })
  context.globalAlpha = 1
}
</script>

<template>
  <SamplePlot :points="points" :colors="colors" :overlay="draw" :editable="editable"
    :inspectable="result !== null" :selected="selected" :descriptions="descriptions"
    instructions-id="svm-plot-hint" @add-point="emit('addPoint', $event)" @select-point="emit('selectPoint', $event)">
    <span v-for="label in knnLabels.slice(0, 2)" :key="label.id"><i class="sample-key" :style="{ background: label.color }" aria-hidden="true"></i>{{ label.name }}</span>
    <span v-if="result"><i class="previous-key" aria-hidden="true"></i>间隔边界</span>
  </SamplePlot>
</template>
