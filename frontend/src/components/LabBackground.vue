<script setup lang="ts">
import { ref, watch, onUnmounted } from 'vue'
const canvas = ref<HTMLCanvasElement | null>(null)
function draw(surface: HTMLCanvasElement) {
  const ctx = surface.getContext('2d')
  const { clientWidth: w, clientHeight: h } = surface
  if (!ctx || !w || !h) return
  const scale = Math.min(1.5, devicePixelRatio)
  surface.width = w * scale
  surface.height = h * scale
  ctx.scale(scale, scale)
  const gradient = ctx.createLinearGradient(0, 0, w, 0)
  gradient.addColorStop(0, '#63ffda')
  gradient.addColorStop(.55, '#83dfff')
  gradient.addColorStop(1, '#d5bdff')
  ctx.fillStyle = gradient
  const columns = Math.ceil(w / (w < 600 ? 5 : 8))
  for (let row = 0; row < 155; row++) {
    const t = row / 154
    ctx.globalAlpha = .18 + .6*Math.exp(-10*t) + .23*t
    ctx.beginPath()
    for (let col = 0; col <= columns; col++) {
      const x = col / columns
      const y = (.76 + 2.45*t + .12*Math.sin(7*x-1.7+18*t) + .05*Math.sin(13*x+t*9) - .21*(2*x-1)**4) / 3
      ctx.moveTo(x*w + 1, y*h)
      ctx.arc(x*w, y*h, 1, 0, Math.PI*2)
    }
    ctx.fill()
  }
}
const observer = new ResizeObserver(() => { if (canvas.value) draw(canvas.value) })
watch(canvas, surface => {
  observer.disconnect()
  if (surface) observer.observe(surface)
})
onUnmounted(() => observer.disconnect())
</script>

<template>
  <div class="panorama" aria-hidden="true"><canvas ref="canvas"></canvas></div>
</template>

<style scoped>
.panorama {
  position: fixed;
  inset: 0 0 auto;
  height: 300dvh;
  pointer-events: none;
  transform: translateY(var(--travel));
  background:
    radial-gradient(ellipse 70% 24% at 0 0, #40c1b6, transparent),
    radial-gradient(ellipse 65% 23% at 95% 2%, #7569dc, transparent),
    radial-gradient(ellipse 70% 22% at 95% 47%, #376cc3, transparent),
    radial-gradient(ellipse 65% 22% at 0 58%, #107f89, transparent),
    radial-gradient(ellipse 80% 26% at 92% 89%, #564999, transparent),
    linear-gradient(#338eaf, #194068 19%, #091e3a 33%, #13335a 54%, #102949 68%, #144f65 90%, #10263f);
}
canvas { width: 100%; height: 100%; }
</style>
