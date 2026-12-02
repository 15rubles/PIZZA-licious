import { Icon, money, type DrinkFlavor, type DrinkSize, type Menu } from '@pizza/shared'
import { useState } from 'react'
import { Dialog } from './Dialog.tsx'

export function DrinkDialog({ menu, flavor, pending, onAdd, onClose }: {
  menu: Menu
  flavor: DrinkFlavor
  pending: boolean
  onAdd: (size: DrinkSize, label: string) => void
  onClose: () => void
}) {
  const [size, setSize] = useState<DrinkSize>('MEDIUM')
  const flavorName = menu.drinkFlavors.find((f) => f.code === flavor)?.name ?? flavor
  const selected = menu.drinkSizes.find((d) => d.code === size)

  return (
    <Dialog labelledBy="drink-h" onClose={onClose} className="drink-dialog">
      <div className="dialog-head">
        <h2 id="drink-h">{flavorName}</h2>
        <button type="button" className="btn btn-soft btn-icon" aria-label="Close" onClick={onClose}>
          <Icon name="close" />
        </button>
      </div>
      <fieldset className="choice-list">
        <legend>Size</legend>
        {menu.drinkSizes.map((d) => (
          <label key={d.code} className={'choice' + (d.code === size ? ' selected' : '')}>
            <input
              type="radio"
              name="drink-size"
              value={d.code}
              checked={d.code === size}
              onChange={() => setSize(d.code)}
            />
            <span className="choice-label">{d.name}</span>
            <span className="choice-price">{money(d.price)}</span>
          </label>
        ))}
      </fieldset>
      <button
        type="button"
        className="btn btn-primary btn-lg btn-block"
        disabled={pending}
        onClick={() => onAdd(size, `${selected?.name ?? ''} ${flavorName}`.trim())}
      >
        Add to order · {money(selected?.price)}
      </button>
    </Dialog>
  )
}
