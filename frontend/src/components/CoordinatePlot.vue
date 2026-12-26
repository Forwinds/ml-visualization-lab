<script setup lang="ts">
import { computed, onDeactivated, onMounted, onUnmounted, ref, watch, watchEffect } from 'vue'
import type { SamplePoint } from '../api/experiments'
import { segment, type PlotOverlay } from './plot'
import { useAnimation } from '../composables/useAnimation'
import { popIn } from '../utils/animation'

const props = defineProps<{
  points: SamplePoint[]
  editable: boolean
  description: string
  cursorLabel?: string
  instructionsId?: string
  colors?: string[]
  overlay?: PlotOverlay
  markers?: SamplePoint[]
  selectMarkers?: boolean
  inspectable?: boolean
}>()
const emit = defineEmits<{
  addPoint: [point: SamplePoint]
  selectMarker: [index: number]
  selectPosition: [point: SamplePoint]
}>()
const canvas = ref<HTMLCanvasElement | null>(null)
const size = ref({ width: 0, height: 0 })
const cursor = ref<SamplePoint | null>(null)
const pointedMarker = ref<number | null>(null)
let observer: ResizeObserver | undefined

const plotInset = { left: 39, top: 19, right: 26, bottom: 34 }
const ticks = [-1, -0.5, 0, 0.5, 1]
const hoveredMarker = computed(() => {
  const index = pointedMarker.value
  if (index === null) return null
  const point = props.markers?.[index]
  if (!point) return null

  const { width, height } = size.value
  return {
    index,
    plotWidth: width - plotInset.left - plotInset.right,
    plotHeight: height - plotInset.top - plotInset.bottom,
    x: plotInset.left + (point.x + 1) * (width - plotInset.left - plotInset.right) / 2,
    y: plotInset.top + (1 - point.y) * (height - plotInset.top - plotInset.bottom) / 2,
  }
})

onMounted(() => {
  if (!canvas.value) return
  observer = new ResizeObserver(([entry]) => {
    size.value = { width: entry.contentRect.width, height: entry.contentRect.height }
  })
  observer.observe(canvas.value)
})

onUnmounted(() => observer?.disconnect())
onDeactivated(() => { pointedMarker.value = null })

function clampCoordinate(value: number) {
  return Math.max(-1, Math.min(1, Math.round(value * 100) / 100))
}

function pointerPosition(event: MouseEvent) {
  if (!canvas.value) return null
  const rect = canvas.value.getBoundingClientRect()
  const width = rect.width - plotInset.left - plotInset.right
  const height = rect.height - plotInset.top - plotInset.bottom
  const x = event.clientX - rect.left - plotInset.left
  const y = event.clientY - rect.top - plotInset.top
  return { width, height, x, y }
}

function markerAt({ width, height, x, y }: NonNullable<ReturnType<typeof pointerPosition>>, radius = 13) {
  let match: number | null = null
  let bestDistance = radius ** 2
  for (const [index, point] of (props.markers ?? []).entries()) {
    const distance = (x - (point.x + 1) * width / 2) ** 2 + (y - (1 - point.y) * height / 2) ** 2
    if (distance < bestDistance) {
      match = index
      bestDistance = distance
    }
  }
  return match
}

watch(() => props.markers?.length, () => { pointedMarker.value = null })

const pointMotion = useAnimation(180)
let entering: SamplePoint | undefined
let leaving: { point: SamplePoint; color: string }[] = []
const samples = computed(() => props.points.map((point, i) => ({
  point, color: props.colors?.[i] ?? '#385973',
})))

// Edits append or remove a suffix. Opening a saved experiment replaces the set.
watch(samples, (next, before) => {
  const shared = Math.min(next.length, before.length)
  for (let i = 0; i < shared; i++) {
    if (next[i].point !== before[i].point) {
      pointMotion.finish()
      return
    }
  }
  if (next.length === before.length) return
  entering = next.length === before.length + 1 ? next[shared].point : undefined
  leaving = before.slice(shared)
  if (entering || leaving.length) pointMotion.start()
  else pointMotion.finish()
})

function inspectPointer(event: PointerEvent) {
  if (event.pointerType === 'touch' || !props.markers?.length) return
  const position = pointerPosition(event)
  pointedMarker.value = position ? markerAt(position) : null
}

function selectPoint(event: MouseEvent) {
  const position = pointerPosition(event)
  if (!position) return
  const marker = props.selectMarkers ? markerAt(position) : null
  if (marker !== null) {
    emit('selectMarker', marker)
    return
  }
  const { width, height, x, y } = position
  if (x < 0 || x > width || y < 0 || y > height) return

  const point = { x: x / width * 2 - 1, y: 1 - y / height * 2 }
  if (props.inspectable) {
    cursor.value = null
    emit('selectPosition', point)
  }
  if (!props.editable) return
  cursor.value = null
  emit('addPoint', { x: clampCoordinate(point.x), y: clampCoordinate(point.y) })
}

function moveCursor(event: KeyboardEvent) {
  if (!props.editable && !props.inspectable) return
  const point = cursor.value ?? { x: 0, y: 0 }
  const increment = 0.05
  switch (event.key) {
    case 'ArrowLeft':
      point.x = clampCoordinate(point.x - increment)
      break
    case 'ArrowRight':
      point.x = clampCoordinate(point.x + increment)
      break
    case 'ArrowDown':
      point.y = clampCoordinate(point.y - increment)
      break
    case 'ArrowUp':
      point.y = clampCoordinate(point.y + increment)
      break
    case 'Enter':
    case ' ':
      if (props.inspectable) emit('selectPosition', { ...point })
      else emit('addPoint', { ...point })
      break
    default:
      return
  }
  event.preventDefault()
  cursor.value = point
}

watchEffect(() => {
  const plot = canvas.value
  const { width, height } = size.value
  const context = plot?.getContext('2d')
  if (!plot || !context || !width || !height) return

  const resolution = window.devicePixelRatio || 1
  const pixelWidth = Math.round(width * resolution)
  const pixelHeight = Math.round(height * resolution)
  if (plot.width !== pixelWidth || plot.height !== pixelHeight) {
    plot.width = pixelWidth
    plot.height = pixelHeight
  }
  context.setTransform(resolution, 0, 0, resolution, 0, 0)
  context.clearRect(0, 0, width, height)
  context.lineWidth = 1

  const { left, top } = plotInset
  const right = width - plotInset.right
  const bottom = height - plotInset.bottom
  const x = (value: number) => left + (value + 1) * (right - left) / 2
  const y = (value: number) => bottom - (value + 1) * (bottom - top) / 2

  context.font = '12px system-ui'
  context.fillStyle = '#4a655f'
  for (const tick of ticks) {
    context.strokeStyle = tick === 0 ? '#9cb3aa' : '#dce7e2'
    segment(context, x(tick), top, x(tick), bottom)
    segment(context, left, y(tick), right, y(tick))
    context.textAlign = 'center'
    context.textBaseline = 'top'
    context.fillText(String(tick), x(tick), bottom + 8)
    context.textAlign = 'right'
    context.textBaseline = 'middle'
    context.fillText(String(tick), left - 7, y(tick))
  }
  context.fillText('x', width - 7, bottom)
  context.fillText('y', left - 7, top - 12)

  context.save()
  context.beginPath()
  context.rect(left, top, right - left, bottom - top)
  context.clip()
  props.overlay?.(context, x, y)
  context.restore()

  const progress = pointMotion.progress.value
  const drawPoint = (point: SamplePoint, color: string, scale: number) => {
    context.fillStyle = color
    context.beginPath()
    context.arc(x(point.x), y(point.y), 4.6 * Math.max(0, scale), 0, Math.PI * 2)
    context.fill()
  }
  for (const { point, color } of samples.value) {
    drawPoint(point, color, point === entering ? popIn(progress) : 1)
  }
  if (progress < 1 && leaving.length) {
    context.globalAlpha = 1 - progress
    for (const { point, color } of leaving) drawPoint(point, color, 1 - progress)
    context.globalAlpha = 1
  }

  const target = cursor.value
  if ((props.editable || props.inspectable) && target) {
    context.strokeStyle = '#087c69'
    segment(context, x(target.x) - 7, y(target.y), x(target.x) + 7, y(target.y))
    segment(context, x(target.x), y(target.y) - 7, x(target.x), y(target.y) + 7)
  }
})
</script>

<template>
  <figure class="chart">
    <div class="plot-surface">
      <canvas
        ref="canvas"
        :class="{ 'is-editable': editable, 'is-pointing-at-marker': inspectable || (selectMarkers && pointedMarker !== null) }"
        :tabindex="editable || inspectable ? 0 : undefined"
        :aria-describedby="editable || inspectable ? instructionsId : undefined"
        :aria-label="cursor && (editable || inspectable)
          ? `${cursorLabel ?? '选点坐标'}，x 为 ${cursor.x}，y 为 ${cursor.y}`
          : description"
        @click="selectPoint"
        @pointermove="inspectPointer"
        @pointerleave="pointedMarker = null"
        @keydown="moveCursor"
        @blur="cursor = null"
      ></canvas>
      <slot v-if="hoveredMarker" name="marker-tooltip" :marker="hoveredMarker" />
    </div>
    <slot />
  </figure>
</template>
