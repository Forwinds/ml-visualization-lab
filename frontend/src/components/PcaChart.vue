<script setup lang="ts">
import { computed } from 'vue'
import type { SamplePoint, PcaResult, VisualRun } from '../api/experiments'
import { blend, lerp, popIn } from '../utils/animation'
import SamplePlot from './SamplePlot.vue'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{
  samples: VisualRun['samples']
  result: PcaResult | null
  progress: number
  selected: number | null
  editable: boolean
  descriptions: string[]
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; selectPoint: [index: number] }>()
const points = computed(() => props.samples.map(sample => sample.point))
const colors = computed(() => points.value.map(() =>
  props.result?.step === 3 ? blend('#64817a', '#abbdbb', props.progress) : '#64817a',
))

const draw: PlotOverlay = (context, x, y) => {
  const result = props.result
  if (!result) return
  const ring = (point: SamplePoint, radius: number) => {
    context.beginPath()
    context.arc(x(point.x), y(point.y), radius, 0, Math.PI * 2)
    context.stroke()
  }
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
</script>

<template>
  <SamplePlot :points="points" :colors="colors" :overlay="draw" :editable="editable"
    :inspectable="result !== null" :selected="selected" :descriptions="descriptions"
    instructions-id="pca-plot-hint" @add-point="emit('addPoint', $event)" @select-point="emit('selectPoint', $event)">
    <span><i class="sample-key" aria-hidden="true"></i>原始样本</span>
    <span v-if="result && result.step >= 2"><i class="line-key tree-cut-key" aria-hidden="true"></i>第一主成分</span>
  </SamplePlot>
</template>
