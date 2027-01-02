import { cutOf, middleOf, moved, room, zoomed } from './framing'

const WIDE = { width: 1200, height: 400 }

it('starts with the largest square in the middle', () => {
  expect(cutOf(WIDE, middleOf(WIDE))).toEqual({ x: 400, y: 0, w: 400, h: 400 })
  expect(cutOf({ width: 300, height: 900 }, middleOf({ width: 300, height: 900 }))).toEqual({ x: 0, y: 300, w: 300, h: 300 })
})

it('follows the finger, and stops at the edge', () => {
  const left = moved(WIDE, middleOf(WIDE), { x: -100, y: 50 })
  expect(cutOf(WIDE, left)).toEqual({ x: 300, y: 0, w: 400, h: 400 })
  const edge = moved(WIDE, left, { x: 5000, y: 0 })
  expect(cutOf(WIDE, edge)).toEqual({ x: 800, y: 0, w: 400, h: 400 })
  expect(cutOf(WIDE, moved(WIDE, edge, { x: -10, y: 0 })).x).toBe(790)
})

it('zooms around what is in the middle, and never shows what is beside the picture', () => {
  const near = zoomed(WIDE, middleOf(WIDE), 2)
  expect(cutOf(WIDE, near)).toEqual({ x: 500, y: 100, w: 200, h: 200 })
  const corner = moved(WIDE, near, { x: 5000, y: 5000 })
  expect(cutOf(WIDE, corner)).toEqual({ x: 1000, y: 200, w: 200, h: 200 })
  expect(cutOf(WIDE, zoomed(WIDE, corner, 1))).toEqual({ x: 800, y: 0, w: 400, h: 400 })
})

it('tells how far it can go each way', () => {
  expect(room(WIDE, middleOf(WIDE))).toEqual({ x: 800, y: 0 })
  expect(room(WIDE, zoomed(WIDE, middleOf(WIDE), 2))).toEqual({ x: 1000, y: 200 })
})
