import type { LogisticRegressionModel } from '../api/experiments'

export function lerp(from: number, to: number, progress: number) {
  return from + (to - from) * progress
}

// Interpolating the normal vector also works for vertical decision boundaries.
export function boundaryFrame(from: LogisticRegressionModel | null, to: LogisticRegressionModel, progress: number) {
  if (progress === 1) return { ...to, opacity: 1 }
  const t = progress * progress * (3 - 2 * progress)
  return {
    wx: lerp(from?.wx ?? 0, to.wx, t),
    wy: lerp(from?.wy ?? 0, to.wy, t),
    bias: lerp(from?.bias ?? 0, to.bias, t),
    opacity: from?.wx || from?.wy ? 1 : t,
  }
}

export function easeOut(progress: number) {
  return 1 - (1 - progress) ** 3
}

export function popIn(progress: number) {
  const t = progress - 1
  return 1 + 2.7 * t ** 3 + 1.7 * t ** 2
}

export function phase(progress: number, start: number, end: number) {
  return Math.max(0, Math.min(1, (progress - start) / (end - start)))
}

export function blend(from: string, to: string, progress: number) {
  if (from === to || progress >= 1) return to
  if (progress <= 0) return from
  return `color-mix(in srgb, ${from}, ${to} ${100 * progress}%)`
}
