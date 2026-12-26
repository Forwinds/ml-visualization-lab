<script setup lang="ts">
import { useAnimation } from '../composables/useAnimation'
import { blend, easeOut, lerp, phase, popIn } from '../utils/animation'
import { computed, watch } from 'vue'
import type { KnnResult, KnnSample, SamplePoint } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { knnLabels } from './knnLabels'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{
  progress: number
  samples: KnnSample[]
  queries: SamplePoint[]
  results: KnnResult[]
  activeQuery: number | null
  classCount: number
  editable: boolean
  choosingQuery: boolean
}>()
const emit = defineEmits<{
  addPoint: [point: SamplePoint]
  selectQuery: [index: number]
}>()
const points = computed(() => props.samples.map(sample => sample.point))
const colors = computed(() => props.samples.map(sample => knnLabels[sample.label].color))

const links = useAnimation(420)
watch(() => props.activeQuery, index => index === null ? links.finish() : links.start())

const drawNeighbors: PlotOverlay = (context, x, y) => {
  const active = props.activeQuery === null ? undefined : props.queries[props.activeQuery]
  const activeResult = props.activeQuery === null ? undefined : props.results[props.activeQuery]
  if (active && activeResult) {
    context.setLineDash([4, 4])
    context.lineWidth = 1.6
    const neighbors = activeResult.neighbors
    for (const [order, index] of neighbors.entries()) {
      const delay = order * 0.48 / Math.max(1, neighbors.length - 1)
      const t = phase(links.progress.value, delay, delay + 0.52)
      if (!t) continue
      const sample = props.samples[index]
      context.strokeStyle = knnLabels[sample.label].color
      segment(context, x(active.x), y(active.y), x(lerp(active.x, sample.point.x, easeOut(t))),
        y(lerp(active.y, sample.point.y, easeOut(t))))
      if (t < 1) {
        context.save()
        context.setLineDash([])
        context.globalAlpha = Math.sin(Math.PI * t)
        context.beginPath()
        context.arc(x(sample.point.x), y(sample.point.y), 6 + t * 5, 0, Math.PI * 2)
        context.stroke()
        context.restore()
      }
    }
    context.setLineDash([])
  }

  props.queries.forEach((query, index) => {
    const result = props.results[index]
    const selected = index === props.activeQuery
    const qx = x(query.x)
    const qy = y(query.y)
    const radius = selected ? 9 + 3 * popIn(links.progress.value) : 9
    context.beginPath()
    context.moveTo(qx, qy - radius)
    context.lineTo(qx + radius, qy)
    context.lineTo(qx, qy + radius)
    context.lineTo(qx - radius, qy)
    context.closePath()
    context.fillStyle = result ? blend('#ffffff', knnLabels[result.prediction].color, props.progress) : '#fff'
    context.fill()
    context.strokeStyle = selected || !result ? '#233e46' : blend('#233e46', '#ffffff', props.progress)
    context.lineWidth = selected ? 2.3 : 1.5
    context.stroke()

    const labelOnLeft = query.x > 0.8
    context.textAlign = labelOnLeft ? 'right' : 'left'
    context.textBaseline = 'middle'
    context.font = `${selected ? '700' : '500'} 11px system-ui`
    context.fillStyle = '#233e46'
    context.fillText(`Q${index + 1}`, qx + (labelOnLeft ? -radius - 5 : radius + 5), y(Math.max(-0.94, Math.min(query.y, 0.94))))
  })
}
</script>

<template>
  <CoordinatePlot
    :points="points"
    :colors="colors"
    :overlay="drawNeighbors"
    :markers="queries"
    :select-markers="choosingQuery || !editable || results.length > 0"
    :editable="editable"
    :description="`KNN 坐标图，有 ${samples.length} 个带标签样本和 ${queries.length} 个待分类点`"
    :cursor-label="choosingQuery ? '待分类点坐标' : '样本点坐标'"
    instructions-id="knn-plot-instructions"
    @add-point="emit('addPoint', $event)"
    @select-marker="emit('selectQuery', $event)"
  >
    <template #marker-tooltip="{ marker }">
      <div v-if="results[marker.index]" role="tooltip" class="plot-tooltip"
        :class="{ 'plot-tooltip-below': marker.y < 58 }"
        :style="{ left: `clamp(58px, ${marker.x}px, calc(100% - 58px))`, top: `${marker.y}px` }">
        <span>Q{{ marker.index + 1 }}</span>
        <strong :style="{ color: knnLabels[results[marker.index].prediction].color }">
          {{ knnLabels[results[marker.index].prediction].name }}
        </strong>
      </div>
    </template>
    <figcaption class="legend">
      <span v-for="label in knnLabels.slice(0, classCount)" :key="label.id">
        <i class="sample-key" :style="{ background: label.color }" aria-hidden="true"></i>{{ label.name }}
      </span>
      <span><i class="query-key" aria-hidden="true"></i>待分类点</span>
    </figcaption>
  </CoordinatePlot>
</template>
