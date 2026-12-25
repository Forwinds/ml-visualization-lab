<script setup lang="ts">
import { computed } from 'vue'
import type { PropagationPoint, PropagationResult, SamplePoint } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { propagatedLabel, propagationLabels, propagationStatus } from './propagationLabels'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{
  samples: PropagationPoint[]
  classCount: number
  result: PropagationResult | null
  selected: number | null
  editable: boolean
}>()
const emit = defineEmits<{
  addPoint: [point: SamplePoint]
  selectPoint: [index: number]
}>()

const points = computed(() => props.samples.map(sample => sample.point))
const colors = computed(() => props.samples.map((sample, index) => {
  const label = propagatedLabel(sample, props.result?.scores[index])
  return label === null ? '#798786' : propagationLabels[label].color
}))

const drawGraph: PlotOverlay = (context, x, y) => {
  if (props.selected !== null) {
    const point = props.samples[props.selected].point
    context.setLineDash([4, 4])
    context.lineWidth = 1.3
    for (const index of props.result?.neighbors[props.selected] ?? []) {
      const neighbor = props.samples[index].point
      context.strokeStyle = colors.value[index]
      segment(context, x(point.x), y(point.y), x(neighbor.x), y(neighbor.y))
    }
    context.setLineDash([])
  }

  props.samples.forEach((sample, index) => {
    const selected = index === props.selected
    const { x: px, y: py } = sample.point
    if (sample.label !== null || selected) {
      context.beginPath()
      context.arc(x(px), y(py), selected ? 11 : 8, 0, Math.PI * 2)
      context.strokeStyle = selected ? '#233e46' : colors.value[index]
      context.lineWidth = selected ? 2.2 : 1.6
      context.stroke()
    }
    if (props.samples.length <= 20 || selected || sample.label !== null) {
      const labelOnLeft = px > 0.8
      context.textAlign = labelOnLeft ? 'right' : 'left'
      context.textBaseline = 'middle'
      context.font = `${selected ? '700' : '500'} 11px system-ui`
      context.fillStyle = '#233e46'
      context.fillText(`P${index + 1}`, x(px) + (labelOnLeft ? -15 : 15), y(Math.max(-0.94, Math.min(py, 0.94))))
    }
  })
}
</script>

<template>
  <CoordinatePlot
    :points="points" :colors="colors" :overlay="drawGraph"
    :markers="points" select-markers :editable="editable"
    :description="`标签传播坐标图，有 ${samples.length} 个样本点`"
    instructions-id="propagation-plot-instructions"
    @add-point="emit('addPoint', $event)" @select-marker="emit('selectPoint', $event)"
  >
    <template #marker-tooltip="{ marker }">
      <div v-if="result" role="tooltip" class="plot-tooltip" :class="{ 'plot-tooltip-below': marker.y < 58 }"
        :style="{ left: `clamp(76px, ${marker.x}px, calc(100% - 76px))`, top: `${marker.y}px` }">
        <span>P{{ marker.index + 1 }}</span>
        <strong :style="{ color: colors[marker.index] }">
          {{ propagationStatus(samples[marker.index], result.scores[marker.index]) }}
        </strong>
      </div>
    </template>
    <figcaption class="legend">
      <span><i class="sample-key" style="background: #798786" aria-hidden="true"></i>标签未确定</span>
      <span v-for="label in propagationLabels.slice(0, classCount)" :key="label.id">
        <i class="sample-key" :style="{ background: label.color }" aria-hidden="true"></i>{{ label.name }}
      </span>
      <span><i class="cluster-key" aria-hidden="true"></i>初始标记</span>
    </figcaption>
  </CoordinatePlot>
</template>
