import { computed, onActivated, onDeactivated, onUnmounted, ref } from 'vue'

export function useAnimation(duration: number) {
  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)')
  const progress = ref(1)
  const running = computed(() => progress.value < 1)
  let active = true
  let frame = 0

  function finish() {
    cancelAnimationFrame(frame)
    progress.value = 1
  }

  function start() {
    finish()
    if (!active || reduced.matches || document.hidden) return
    const startTime = performance.now()
    progress.value = 0
    function tick(now: number) {
      progress.value = Math.max(0, Math.min(1, (now - startTime) / duration))
      if (running.value) frame = requestAnimationFrame(tick)
    }
    frame = requestAnimationFrame(tick)
  }

  reduced.addEventListener('change', finish)
  document.addEventListener('visibilitychange', finish)
  onActivated(() => { active = true })
  onDeactivated(() => { active = false; finish() })
  onUnmounted(() => {
    active = false
    finish()
    reduced.removeEventListener('change', finish)
    document.removeEventListener('visibilitychange', finish)
  })
  return { progress, running, start, finish }
}
