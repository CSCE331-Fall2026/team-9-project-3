/**
 * Form for adding one whole meal to the shared cart: a size, its side, and its entrees.
 * The number of entree boxes follows the size, so a Plate can never get a third entree.
 * The server checks the same rules again and works out the price.
 * @module components/SharedMealBuilder
 */

import { useState } from 'react'
import { formatPrice, visibleItems } from '../lib/menu'
import { slotsFor } from '../lib/ticket'
import './sharedCart.css'

/**
 * Renders the size, side, and entree dropdowns and the Add meal button, which stays disabled
 * until every box is filled. A La Carte is left out because a shared cart meal needs a side.
 *
 * @param {object} props
 * @param {{addMeal: function(object): Promise<boolean>, adding: boolean}} props.shared shared cart actions
 * @param {Array<object>} props.menuItems menu items to choose from
 * @returns {JSX.Element} the form
 */
function SharedMealBuilder({ shared, menuItems }) {
  const [sizeId, setSizeId] = useState('')
  const [sideId, setSideId] = useState('')
  const [entreeIds, setEntreeIds] = useState([])

  const available = visibleItems(menuItems).filter((item) => item.available)
  // A La Carte has no side slot, so it is not a shared cart meal.
  const sizes = available.filter((item) => item.category === 'Size' && slotsFor(item.name)?.sides > 0)
  const sides = available.filter((item) => item.category === 'Side')
  const entrees = available.filter((item) => item.category === 'Entree')

  const size = sizes.find((item) => String(item.id) === sizeId)
  const slots = size ? slotsFor(size.name) : null
  const ready = Boolean(slots) && Boolean(sideId) && entreeIds.length > 0 && entreeIds.every(Boolean)

  /**
   * Selects a size and resets the entree boxes to that size's count.
   *
   * @param {string} value size id from the dropdown, or "" to clear
   * @returns {void}
   */
  function pickSize(value) {
    setSizeId(value)
    const picked = sizes.find((item) => String(item.id) === value)
    setEntreeIds(picked ? Array(slotsFor(picked.name).entrees).fill('') : [])
  }

  /**
   * Fills one entree box.
   *
   * @param {number} index which entree box
   * @param {string} value entree id from the dropdown
   * @returns {void}
   */
  function pickEntree(index, value) {
    setEntreeIds((current) => current.map((id, i) => (i === index ? value : id)))
  }

  /**
   * Sends the meal to the shared cart and resets the form when it is added.
   *
   * @param {Event} event form submit event
   * @returns {Promise<void>}
   */
  async function submit(event) {
    event.preventDefault()
    if (!ready) {
      return
    }
    const added = await shared.addMeal({
      sizeId: Number(sizeId),
      sideIds: [Number(sideId)],
      entreeIds: entreeIds.map(Number),
    })
    if (added) {
      pickSize('')
      setSideId('')
    }
  }

  return (
    <form className="shared-cart__add" onSubmit={submit}>
      <fieldset className="shared-cart__meal-form">
        <legend>Add a meal</legend>
        <p className="shared-cart__note">Choose a size. Then choose its side and entrees.</p>

        <label htmlFor="shared-meal-size">Size</label>
        <select id="shared-meal-size" value={sizeId} onChange={(e) => pickSize(e.target.value)}>
          <option value="">Choose a size…</option>
          {sizes.map((item) => (
            <option key={item.id} value={item.id}>
              {item.name} (${Number(item.basePrice).toFixed(2)})
            </option>
          ))}
        </select>

        {slots ? (
          <>
            <label htmlFor="shared-meal-side">Side</label>
            <select id="shared-meal-side" value={sideId} onChange={(e) => setSideId(e.target.value)}>
              <option value="">Choose a side…</option>
              {sides.map((item) => (
                <option key={item.id} value={item.id}>{item.name}</option>
              ))}
            </select>

            {entreeIds.map((entreeId, index) => (
              <div key={index} className="shared-cart__slot">
                <label htmlFor={`shared-meal-entree-${index}`}>
                  {slots.entrees === 1 ? 'Entree' : `Entree ${index + 1} of ${slots.entrees}`}
                </label>
                <select
                  id={`shared-meal-entree-${index}`}
                  value={entreeId}
                  onChange={(e) => pickEntree(index, e.target.value)}
                >
                  <option value="">Choose an entree…</option>
                  {entrees.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name} ({formatPrice(item)})
                    </option>
                  ))}
                </select>
              </div>
            ))}
          </>
        ) : null}

        <div className="shared-cart__actions">
          <button type="submit" disabled={!ready || shared.adding}>
            {shared.adding ? 'Adding…' : 'Add meal'}
          </button>
        </div>
      </fieldset>
    </form>
  )
}

export default SharedMealBuilder
