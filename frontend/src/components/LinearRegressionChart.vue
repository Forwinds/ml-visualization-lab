<script setup lang="ts">
import type { RegressionLine, SamplePoint } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{
  points: SamplePoint[]
  line: RegressionLine | null
  previousLine: RegressionLine | null
  editable: boolean
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint] }>()

const drawRegression: PlotOverlay = (context, x, y) => {
  function drawLine(line: RegressionLine, color: string, dash: number[]) {
    context.strokeStyle = color
    context.lineWidth = 2.5
    context.setLineDash(dash)
    segment(context, x(-1), y(line.intercept - line.slope), x(1), y(line.intercept + line.slope))
    context.setLineDash([])
  }

  const line = props.line
  if (line) {
    context.strokeStyle = '#b86c49'
    context.setLineDash([3, 4])
    for (const point of props.points) {
      segment(context, x(point.x), y(point.y), x(point.x), y(line.slope * point.x + line.intercept))
    }
    context.setLineDash([])
  }
  if (props.previousLine) drawLine(props.previousLine, '#76978e', [6, 5])
  if (line) drawLine(line, '#087c69', [])
}
</script>

<template>
  <CoordinatePlot
    :points="points"
    :editable="editable"
    :description="`线性回归坐标图，当前有 ${points.length} 个样本点`"
    instructions-id="plot-instructions"
    :overlay="drawRegression"
    @add-point="emit('addPoint', $event)"
  >
    <figcaption v-if="line" class="legend">
      <span><i class="sample-key" aria-hidden="true"></i>样本</span>
      <span><i class="line-key" aria-hidden="true"></i>当前直线</span>
      <span v-if="previousLine"><i class="previous-key" aria-hidden="true"></i>上一步直线</span>
      <span><i class="residual-key" aria-hidden="true"></i>误差</span>
    </figcaption>
  </CoordinatePlot>
</template>
