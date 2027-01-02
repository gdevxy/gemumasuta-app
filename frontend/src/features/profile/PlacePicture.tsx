import { type PointerEvent, useRef, useState } from 'react'
import { useBringOwnPicture } from '@/api/identity'
import { Button, type Cut, cutOut, Dialog, ErrorNote, type Size } from '@/ui'
import { CLOSEST, cutOf, middleOf, moved, room, zoomed } from './framing'

/** Twice what the server keeps, which makes it small in its own way. */
const LONGEST_SIDE = 768

export interface ChosenPicture { file: File; url: string; size: Size }

const placed = (size: Size, cut: Cut) => ({
  width: `${(size.width / cut.w) * 100}%`,
  height: `${(size.height / cut.h) * 100}%`,
  left: `${(-cut.x / cut.w) * 100}%`,
  top: `${(-cut.y / cut.h) * 100}%`,
})

/** Lets the game master say which part of a picture is shown. */
export function PlacePicture({ chosen: { file, url, size }, onClose, onKept }: { chosen: ChosenPicture; onClose: () => void; onKept: () => void }) {
  const [framing, setFraming] = useState(() => middleOf(size))
  const last = useRef<{ x: number; y: number } | null>(null)
  const keep = useBringOwnPicture()
  const cut = cutOf(size, framing)
  const free = room(size, framing)

  const drag = ({ clientX: x, clientY: y, currentTarget }: PointerEvent) => {
    const from = last.current
    if (!from) return
    last.current = { x, y }
    const width = currentTarget.clientWidth
    setFraming((now) => {
      const scale = cutOf(size, now).w / width
      return moved(size, now, { x: (from.x - x) * scale, y: (from.y - y) * scale })
    })
  }
  const letGo = () => { last.current = null }
  const save = () => keep.mutate(() => cutOut(file, cut, LONGEST_SIDE), { onSuccess: onKept })

  const position = (axis: 'x' | 'y', label: string) => (
    <input
      type="range" min={0} max={100} className="sr-only" aria-label={label} disabled={free[axis] < 1}
      value={free[axis] < 1 ? 50 : (cut[axis] / free[axis]) * 100} step="any"
      onChange={({ target }) => setFraming((now) => moved(size, now, { x: 0, y: 0, [axis]: (Number(target.value) / 100) * free[axis] - cutOf(size, now)[axis] }))}
    />
  )

  return (
    <Dialog
      open title="Place your picture" onClose={() => { if (!keep.isPending) onClose() }}
      actions={
        <>
          <Button look="go" icon="check" aria-disabled={keep.isPending} onClick={() => { if (!keep.isPending) save() }}>{keep.isPending ? 'Bringing it in' : 'Use this picture'}</Button>
          <Button disabled={keep.isPending} onClick={onClose}>Cancel</Button>
        </>
      }
    >
      <p className="text-mute">Drag it until the circle shows what you want.</p>
      <div
        data-testid="frame"
        className="relative mx-auto mt-5 aspect-square w-[min(300px,100%)] cursor-grab touch-none overflow-hidden rounded-control bg-black select-none active:cursor-grabbing has-focus-visible:outline-3 has-focus-visible:outline-offset-3 has-focus-visible:outline-(--focus)"
        onPointerDown={(event) => {
          if (!event.isPrimary || event.button !== 0) return
          last.current = { x: event.clientX, y: event.clientY }
          event.currentTarget.setPointerCapture(event.pointerId)
        }}
        onPointerMove={(event) => { if (event.isPrimary) drag(event) }}
        onPointerUp={letGo}
        onPointerCancel={letGo}
      >
        <img src={url} alt="" draggable={false} className="pointer-events-none absolute max-w-none" style={placed(size, cut)} />
        <span aria-hidden="true" className="pointer-events-none absolute inset-0 rounded-full shadow-[inset_0_0_0_2px_rgb(255_255_255/.9),0_0_0_200px_rgb(0_0_0/.6)]" />
        {position('x', 'From left to right')}
        {position('y', 'From top to bottom')}
      </div>
      <label className="mx-auto mt-4 flex w-[min(300px,100%)] items-center gap-3.5 font-semibold">
        Zoom
        <input
          type="range" min={1} max={CLOSEST} step={0.05} value={framing.zoom} className="h-11 min-w-0 flex-1 cursor-pointer accent-(--accent)"
          onChange={({ target }) => setFraming((now) => zoomed(size, now, Number(target.value)))}
        />
      </label>
      {keep.isError && <ErrorNote error={keep.error} title="Your picture was not kept" className="mt-4" />}
    </Dialog>
  )
}
