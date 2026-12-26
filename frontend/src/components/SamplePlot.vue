<script setup lang="ts">
import { watch } from 'vue'
import { useAnimation } from '../composables/useAnimation'
import type { SamplePoint } from '../api/experiments'
import { popIn } from '../utils/animation'
import CoordinatePlot from './CoordinatePlot.vue'
import { type PlotOverlay } from './plot'

const props = defineProps<{
  points: SamplePoint[]
  colors: string[]
  selected: number | null
  editable: boolean
  inspectable: boolean
  instructionsId: string
  descriptions: string[]
  overlay: PlotOverlay
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; selectPoint: [index: number] }>()
const selection = useAnimation(230)
watch(() => props.selected, id => id === null ? selection.finish() : selection.start())

const draw: PlotOverlay = (context, x, y) => {
  props.overlay(context, x, y)
  if (props.selected === null) return
  const point = props.points[props.selected]
  context.strokeStyle = '#233e46'
  context.lineWidth = 2.1
  context.beginPath()
  context.arc(x(point.x), y(point.y), 6 + 5 * popIn(selection.progress.value), 0, Math.PI * 2)
  context.stroke()
}
</script>

<template>
  <CoordinatePlot :points="points" :colors="colors" :overlay="draw" :editable="editable"
    :markers="inspectable ? points : undefined" :select-markers="inspectable"
    :description="`算法画布，有 ${points.length} 个样本点`" :instructions-id="instructionsId"
    @add-point="emit('addPoint', $event)" @select-marker="emit('selectPoint', $event)">
    <template #marker-tooltip="{ marker }">
      <slot name="hover" :marker="marker" />
      <div role="tooltip" class="plot-tooltip" :class="{ 'plot-tooltip-below': marker.y < 58 }"
        :style="{ left: `clamp(90px, ${marker.x}px, calc(100% - 90px))`, top: `${marker.y}px` }">
        P{{ marker.index + 1 }} · {{ descriptions[marker.index] }}
      </div>
    </template>
    <figcaption class="legend">
      <slot />
    </figcaption>
  </CoordinatePlot>
</template>
