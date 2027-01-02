import type { Cut, Size } from '@/ui'

interface Point { x: number; y: number }
/** The middle of what is shown, in the picture, and how much larger it is than it has to be. */
export interface Framing extends Point { zoom: number }

export const CLOSEST = 4

const between = (least: number, value: number, most: number) => Math.min(most, Math.max(least, value))

const sideOf = ({ width, height }: Size, zoom: number) => Math.min(width, height) / zoom

const inside = (picture: Size, { x, y, zoom }: Framing): Framing => {
  const half = sideOf(picture, zoom) / 2
  return { x: between(half, x, picture.width - half), y: between(half, y, picture.height - half), zoom }
}

export const middleOf = ({ width, height }: Size): Framing => ({ x: width / 2, y: height / 2, zoom: 1 })

export const moved = (picture: Size, { x, y, zoom }: Framing, by: Point) => inside(picture, { x: x + by.x, y: y + by.y, zoom })

export const zoomed = (picture: Size, framing: Framing, zoom: number) => inside(picture, { ...framing, zoom })

export const cutOf = (picture: Size, { x, y, zoom }: Framing): Cut => {
  const side = sideOf(picture, zoom)
  return { x: x - side / 2, y: y - side / 2, w: side, h: side }
}

/** How far the cut can go from the left and from the top. */
export const room = (picture: Size, { zoom }: Framing): Point => {
  const side = sideOf(picture, zoom)
  return { x: picture.width - side, y: picture.height - side }
}
