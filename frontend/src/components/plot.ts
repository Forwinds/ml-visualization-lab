type ToPixel = (value: number) => number

export type PlotOverlay = (context: CanvasRenderingContext2D, x: ToPixel, y: ToPixel) => void

export function segment(context: CanvasRenderingContext2D, x1: number, y1: number, x2: number, y2: number) {
  context.beginPath()
  context.moveTo(x1, y1)
  context.lineTo(x2, y2)
  context.stroke()
}
