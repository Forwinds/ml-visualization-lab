import type { PropagationPoint, PropagationScore } from '../api/experiments'
import { knnLabels } from './knnLabels'

export const propagationLabels = knnLabels
const scoreTolerance = 1e-9

export function propagatedLabel(point: PropagationPoint, score?: PropagationScore) {
  if (point.label !== null) return point.label
  if (!score) return null
  const highest = Math.max(...score.values)
  if (highest <= scoreTolerance) return null
  const leaders = score.values.flatMap((value, index) => highest - value <= scoreTolerance ? [index] : [])
  return leaders.length === 1 ? leaders[0] : null
}

export function propagationStatus(point: PropagationPoint, score?: PropagationScore) {
  const label = propagatedLabel(point, score)
  if (label !== null) return propagationLabels[label].name
  if (score?.values.some(value => value > scoreTolerance)) return '标签未分出胜负'
  return '无标签'
}
