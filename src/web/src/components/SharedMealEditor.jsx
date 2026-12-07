/**
 * Inline editor for a meal the signed-in customer already added to the shared cart.
 * @module components/SharedMealEditor
 */

import { useEffect, useState } from 'react'
import { formatPrice, visibleItems } from '../lib/menu'
import { slotsFor } from '../lib/ticket'

/**
 * Builds the editor's form state from a saved meal, padding the entree list to the size's count.
 *
 * @param {{sizeName: string, sizeId: number, sideIds: (number[]|undefined), entreeIds: (number[]|undefined)}} meal meal from the server
 * @returns {{sizeId: string, sideId: string, entreeIds: string[]}} form values as strings
 */
function draftFrom(meal) {
  const slots = slotsFor(meal.sizeName)
  const entreeIds = (meal.entreeIds || []).map(String)
  const needed = slots ? slots.entrees : entreeIds.length
  while (entreeIds.length < needed) {
    entreeIds.push('')
  }
  return {
    sizeId: String(meal.sizeId || ''),
    sideId: String((meal.sideIds || [])[0] || ''),
    entreeIds: entreeIds.slice(0, needed || entreeIds.length),
  }
}

/**
 * Reports whether a draft has a size, a side, and every entree slot filled.
 *
 * @param {{sideId: string, entreeIds: string[]}} draft form values
 * @param {?{entrees: number}} slots slots for the chosen size
 * @returns {boolean} true when the change can be saved
 */
function complete(draft, slots) {
  return Boolean(slots)
    && Boolean(draft.sideId)
    && draft.entreeIds.length === slots.entrees
    && draft.entreeIds.every(Boolean)
}

/**
 * Edits one meal already in the shared cart. A change is saved once the size, side, and every
 * entree slot are filled. An unfinished change stays on screen until then, so a refresh from a
 * friend does not wipe it. If the server refuses the change, the saved meal is shown again.
 *
 * @param {object} props
 * @param {object} props.meal meal from the server, with its ids
 * @param {Array<object>} props.menuItems menu items to choose from
 * @param {boolean} props.disabled disables the dropdowns while another change runs
 * @param {function(object): Promise<boolean>} props.onSave saves `{ sizeId, sideIds, entreeIds }`
 * @returns {JSX.Element} the dropdowns
 */
function SharedMealEditor({ meal, menuItems, disabled, onSave }) {
  const available = visibleItems(menuItems).filter((item) => item.available)
  const sizes = available.filter((item) => item.category === 'Size' && slotsFor(item.name)?.sides > 0)
  const sides = available.filter((item) => item.category === 'Side')
  const entrees = available.filter((item) => item.category === 'Entree')
  const [draft, setDraft] = useState(() => draftFrom(meal))
  const [holding, setHolding] = useState(false)
  const [note, setNote] = useState('')

  const serverKey = `${meal.sizeId}|${(meal.sideIds || []).join(',')}|${(meal.entreeIds || []).join(',')}`

  useEffect(() => {
    if (holding) return
    setDraft(draftFrom(meal))
  }, [serverKey, holding, meal])

  const size = sizes.find((item) => String(item.id) === draft.sizeId)
  const slots = size ? slotsFor(size.name) : slotsFor(meal.sizeName)

  /**
   * Stores a draft and saves it when it is complete; otherwise holds it on screen.
   *
   * @param {{sizeId: string, sideId: string, entreeIds: string[]}} next new form values
   * @returns {Promise<void>}
   */
  async function commit(next) {
    setDraft(next)
    const nextSlots = sizes.find((item) => String(item.id) === next.sizeId)
    const rules = nextSlots ? slotsFor(nextSlots.name) : null
    if (!complete(next, rules)) {
      setHolding(true)
      return
    }
    setHolding(true)
    const saved = await onSave({
      sizeId: Number(next.sizeId),
      sideIds: [Number(next.sideId)],
      entreeIds: next.entreeIds.map(Number),
    })
    setHolding(false)
    if (!saved) {
      setDraft(draftFrom(meal))
    }
  }

  /**
   * Changes the size. A smaller size is refused while the meal still has too many entrees.
   *
   * @param {string} value size id from the dropdown
   * @returns {void}
   */
  function pickSize(value) {
    const picked = sizes.find((item) => String(item.id) === value)
    const count = picked ? slotsFor(picked.name).entrees : 0
    const filled = draft.entreeIds.filter(Boolean)
    if (filled.length > count) {
      const label = `${count} entree${count === 1 ? '' : 's'}`
      setNote(`${picked.name} includes ${label}. Clear one first.`)
      return
    }
    setNote('')
    const entreeIds = filled.slice()
    while (entreeIds.length < count) entreeIds.push('')
    commit({ ...draft, sizeId: value, entreeIds })
  }

  return (
    <div className="shared-cart__editor">
      <label className="shared-cart__slot" htmlFor={`shared-edit-size-${meal.id}`}>
        <span>Size</span>
        <select
          id={`shared-edit-size-${meal.id}`}
          value={draft.sizeId}
          disabled={disabled}
          onChange={(event) => pickSize(event.target.value)}
        >
          {sizes.map((item) => (
            <option key={item.id} value={item.id}>
              {item.name} (${Number(item.basePrice).toFixed(2)})
            </option>
          ))}
        </select>
      </label>
      {slots?.sides > 0 ? (
        <label className="shared-cart__slot" htmlFor={`shared-edit-side-${meal.id}`}>
          <span>Side</span>
          <select
            id={`shared-edit-side-${meal.id}`}
            value={draft.sideId}
            disabled={disabled}
            onChange={(event) => commit({ ...draft, sideId: event.target.value })}
          >
            <option value="">Choose a side…</option>
            {sides.map((item) => (
              <option key={item.id} value={item.id}>{item.name}</option>
            ))}
          </select>
        </label>
      ) : null}
      {(slots ? draft.entreeIds.slice(0, slots.entrees) : draft.entreeIds).map((entreeId, index) => (
        <label className="shared-cart__slot" htmlFor={`shared-edit-entree-${meal.id}-${index}`} key={index}>
          <span>{(slots?.entrees || 1) === 1 ? 'Entree' : `Entree ${index + 1}`}</span>
          <select
            id={`shared-edit-entree-${meal.id}-${index}`}
            value={entreeId}
            disabled={disabled}
            onChange={(event) => {
              setNote('')
              const entreeIds = event.target.value
                ? draft.entreeIds.map((id, i) => (i === index ? event.target.value : id))
                : draft.entreeIds.filter((_, i) => i !== index)
              const count = slots?.entrees || entreeIds.length
              while (entreeIds.length < count) entreeIds.push('')
              commit({ ...draft, entreeIds: entreeIds.slice(0, count) })
            }}
          >
            <option value="">{entreeId ? 'Remove entree' : 'Choose an entree…'}</option>
            {entrees.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name} ({formatPrice(item)})
              </option>
            ))}
          </select>
        </label>
      ))}
      {note ? <p className="shared-cart__note">{note}</p> : null}
      {holding && !complete(draft, slots) ? (
        <p className="shared-cart__note">Choose the remaining items to save this change.</p>
      ) : null}
    </div>
  )
}

export default SharedMealEditor
