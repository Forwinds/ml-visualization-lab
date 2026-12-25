<script setup lang="ts">
import { computed } from 'vue'
import type { DecisionTreeResult, DecisionTreeSample, SamplePoint } from '../api/experiments'
import CoordinatePlot from './CoordinatePlot.vue'
import { knnLabels } from './knnLabels'
import { segment, type PlotOverlay } from './plot'

const props = defineProps<{
  samples: DecisionTreeSample[]
  result: DecisionTreeResult | null
  selected: number | null
  editable: boolean
}>()
const emit = defineEmits<{ addPoint: [point: SamplePoint]; selectRegion: [id: number] }>()
const labels = knnLabels.slice(0, 2)
const points = computed(() => props.samples.map(sample => sample.point))
const colors = computed(() => props.samples.map(sample => labels[sample.label].color))

function inspect(point: SamplePoint) {
  const region = props.result?.regions.find(region => point.x >= region.minX && point.x <= region.maxX
    && point.y >= region.minY && point.y <= region.maxY)
  if (region) emit('selectRegion', region.id)
}

const drawTree: PlotOverlay = (context, x, y) => {
  if (!props.result) return
  for (const region of props.result.regions) {
    const left = x(region.minX)
    const top = y(region.maxY)
    const width = x(region.maxX) - left
    const height = y(region.minY) - top
    const selected = region.id === props.selected
    context.globalAlpha = selected ? 0.22 : 0.09
    context.fillStyle = labels[region.aCount >= region.bCount ? 0 : 1].color
    context.fillRect(left, top, width, height)
    context.globalAlpha = 1
    if (width >= 38 && height >= 27) {
      context.fillStyle = '#294a45'
      context.font = `${selected ? 700 : 500} 12px system-ui`
      context.textBaseline = 'top'
      context.textAlign = 'left'
      context.fillText(`R${region.id}`, left + 10, top + 8)
    }
  }

  const latest = props.result.cuts.length - 1
  props.result.cuts.forEach((cut, index) => {
    context.strokeStyle = index === latest ? '#233e46' : '#648177'
    context.lineWidth = index === latest ? 2.4 : 1.4
    if (cut.axis === 'x') segment(context, x(cut.threshold), y(cut.start), x(cut.threshold), y(cut.end))
    else segment(context, x(cut.start), y(cut.threshold), x(cut.end), y(cut.threshold))
  })
}
</script>

<template>
  <CoordinatePlot :points="points" :colors="colors" :overlay="drawTree" :editable="editable"
    :inspectable="result !== null" :description="`决策树坐标图，有 ${samples.length} 个样本点`"
    instructions-id="decision-tree-plot-instructions" @add-point="emit('addPoint', $event)" @select-position="inspect">
    <figcaption class="legend">
      <span v-for="label in labels" :key="label.id"><i class="sample-key" :style="{ background: label.color }" aria-hidden="true"></i>{{ label.name }}</span>
      <span v-if="result?.cuts.length"><i class="line-key tree-cut-key" aria-hidden="true"></i>最新切线</span>
    </figcaption>
  </CoordinatePlot>
</template>
