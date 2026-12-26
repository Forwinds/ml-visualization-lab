<script setup lang="ts">
import { computed } from 'vue'
import type { KnnSample, LogisticRegressionModel, LogisticRegressionResult, SamplePoint } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { knnLabels } from './knnLabels'
import { segment, type PlotOverlay } from './plot'
import { boundaryFrame } from '../utils/animation'

const props = defineProps<{
  samples: KnnSample[]
  result: LogisticRegressionResult | null
  progress: number
  probe: SamplePoint | null
  editable: boolean
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; inspect: [point: SamplePoint] }>()
const labels = knnLabels.slice(0, 2)
const points = computed(() => props.samples.map(sample => sample.point))
const colors = computed(() => props.samples.map(sample => labels[sample.label].color))
const corners = [{ x: -1, y: -1 }, { x: 1, y: -1 }, { x: 1, y: 1 }, { x: -1, y: 1 }]

function divide(model: LogisticRegressionModel) {
  const sides: [SamplePoint[], SamplePoint[]] = [[], []]
  const boundary: SamplePoint[] = []
  const scores = corners.map(point => model.wx * point.x + model.wy * point.y + model.bias)
  if (scores.every(score => score === 0)) return { sides, boundary }

  corners.forEach((point, index) => {
    const next = (index + 1) % corners.length
    const side = scores[index] >= 0 ? 1 : 0
    sides[side].push(point)
    if (side === (scores[next] >= 0 ? 1 : 0)) return

    const fraction = scores[index] / (scores[index] - scores[next])
    const intersection = {
      x: point.x + fraction * (corners[next].x - point.x),
      y: point.y + fraction * (corners[next].y - point.y),
    }
    boundary.push(intersection)
    sides[0].push(intersection)
    sides[1].push(intersection)
  })
  return { sides, boundary }
}

const drawModel: PlotOverlay = (context, x, y) => {
  if (!props.result) return
  const frame = boundaryFrame(props.result.previousModel, props.result.model, props.progress)
  const { sides, boundary } = divide(frame)
  sides.forEach((polygon, label) => {
    if (polygon.length < 3) return
    context.beginPath()
    context.moveTo(x(polygon[0].x), y(polygon[0].y))
    polygon.slice(1).forEach(point => context.lineTo(x(point.x), y(point.y)))
    context.closePath()
    context.fillStyle = labels[label].color
    context.globalAlpha = 0.12 * frame.opacity
    context.fill()
    context.globalAlpha = 1
  })
  const previous = divide(props.result.previousModel).boundary
  if (previous.length === 2) {
    context.strokeStyle = '#698078'
    context.lineWidth = 1.5
    context.setLineDash([6, 4])
    segment(context, x(previous[0].x), y(previous[0].y), x(previous[1].x), y(previous[1].y))
    context.setLineDash([])
  }
  if (boundary.length === 2) {
    context.globalAlpha = frame.opacity
    context.strokeStyle = '#233e46'
    context.lineWidth = 2.2
    segment(context, x(boundary[0].x), y(boundary[0].y), x(boundary[1].x), y(boundary[1].y))
    context.globalAlpha = 1
  }
  if (props.probe) {
    context.beginPath()
    context.arc(x(props.probe.x), y(props.probe.y), 9, 0, 2 * Math.PI)
    context.strokeStyle = '#233e46'
    context.lineWidth = 1.8
    context.stroke()
  }
}
</script>

<template>
  <CoordinatePlot :points="points" :colors="colors" :overlay="drawModel" :editable="editable"
    :inspectable="result !== null" :description="`逻辑回归坐标图，有 ${samples.length} 个样本点`"
    instructions-id="logistic-plot-instructions" @add-point="emit('addPoint', $event)" @select-position="emit('inspect', $event)">
    <figcaption class="legend">
      <span v-for="item in labels" :key="item.id"><i class="sample-key" :style="{ background: item.color }" aria-hidden="true"></i>{{ item.name }}</span>
      <span v-if="result && (result.model.wx || result.model.wy)"><i class="line-key tree-cut-key" aria-hidden="true"></i>当前分类边界</span>
      <span v-if="result && (result.previousModel.wx || result.previousModel.wy)"><i class="previous-key" aria-hidden="true"></i>上一步边界</span>
    </figcaption>
  </CoordinatePlot>
</template>
