import { type ReactNode, useEffect, useRef, useState } from 'react'
import { explain } from '@/api/client'
import type { Me } from '@/api/contract'
import { useRemoveOwnPicture } from '@/api/identity'
import { Icon, IconButton, PictureInput, useToast } from '@/ui'
import { type ChosenPicture, PlacePicture } from './PlacePicture'

const open = async (file: File): Promise<ChosenPicture> => {
  const url = URL.createObjectURL(file)
  const picture = new Image()
  picture.src = url
  try {
    await picture.decode()
    return { file, url, size: { width: picture.naturalWidth, height: picture.naturalHeight } }
  } catch (error) {
    URL.revokeObjectURL(url)
    throw error
  }
}

const ICON_LABEL = 'relative inline-grid size-11 cursor-pointer place-items-center rounded-control text-mute transition-colors hover:bg-soft hover:text-ink has-focus-visible:outline-3 has-focus-visible:outline-offset-3 has-focus-visible:outline-(--focus)'

/** The picture a game master brings, as a choice of its own. `children` is that choice, once there is one. */
export function OwnPicture({ me, children }: { me: Me; children: ReactNode }) {
  const toast = useToast()
  const remove = useRemoveOwnPicture()
  const place = useRef<HTMLDivElement>(null)
  const [chosen, setChosen] = useState<ChosenPicture | null>(null)
  const focusOn = (type: 'radio' | 'file') => place.current?.querySelector<HTMLInputElement>(`input[type=${type}]`)?.focus()
  useEffect(() => () => { if (chosen) URL.revokeObjectURL(chosen.url) }, [chosen])

  const isThere = Boolean(me.ownPicture)
  const wasThere = useRef(isThere)
  /** Whatever was pressed to add or remove it is gone by then, and the keyboard goes on beside it. */
  useEffect(() => {
    if (chosen || wasThere.current === isThere) return
    wasThere.current = isThere
    if (document.activeElement === document.body) focusOn(isThere ? 'radio' : 'file')
  }, [chosen, isThere])

  const choose = (file: File | undefined) => {
    focusOn('file')
    if (file) open(file).then(setChosen, () => toast("This picture can't be opened. Try a JPEG or a PNG."))
  }
  const input = <PictureInput idle={!remove.isPending} onFile={choose} />

  return (
    <div ref={place} className="grid content-start justify-items-center gap-1">
      {me.ownPicture ? (
        <>
          {children}
          <div className="flex">
            <label title="Replace your picture" className={ICON_LABEL}>
              {input}
              <span className="sr-only">Replace your picture</span>
              <Icon name="upload" />
            </label>
            <IconButton
              icon="remove" label="Remove your picture" aria-disabled={remove.isPending}
              onClick={() => { if (!remove.isPending) remove.mutate(undefined, { onError: (error) => toast(`Not removed. ${explain(error)}`) }) }}
            />
          </div>
        </>
      ) : (
        <label className="group/add relative grid cursor-pointer content-start justify-items-center gap-2 text-center">
          {input}
          <span className="rounded-full p-1.5 group-has-focus-visible/add:outline-3 group-has-focus-visible/add:outline-offset-3 group-has-focus-visible/add:outline-(--focus)">
            <span className="grid size-20 place-items-center rounded-full border-2 border-dashed border-current text-mute transition-colors group-hover/add:bg-soft group-hover/add:text-ink"><Icon name="upload" size={26} /></span>
          </span>
          <span className="leading-tight text-mute group-hover/add:text-ink">Add your own</span>
        </label>
      )}
      {chosen && <PlacePicture chosen={chosen} onClose={() => setChosen(null)} onKept={() => setChosen(null)} />}
    </div>
  )
}
