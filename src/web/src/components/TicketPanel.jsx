/**
 * The order side panel used by My cart and the cashier ticket.
 * @module components/TicketPanel
 */

import { formatMoney } from '../lib/order'
import { visibleItems } from '../lib/menu'
import {
  mealComplete,
  mealPrice,
  mealStatus,
  slotsFor,
  ticketSubtotal,
} from '../lib/ticket'
import './order.css'

/**
 * Lists the available menu items in one category for a dropdown.
 *
 * @param {Array<object>} menuItems menu items
 * @param {string} category category to keep
 * @returns {Array<object>} matching items
 */
function choices(menuItems, category) {
  return visibleItems(menuItems).filter((item) => item.available !== false && item.category === category)
}

/**
 * Shows each meal with labelled dropdowns for its size, sides, and entrees, the extras with
 * quantity buttons, the subtotal, and the save or place button. The button stays disabled while
 * the ticket is empty or a meal is unfinished, and a status line says what is missing.
 *
 * @param {object} props
 * @param {Ticket} props.ticket current ticket
 * @param {object} props.actions edit actions from {@link useOrder} or {@link useCart}
 * @param {Array<object>} [props.menuItems=[]] menu items for the dropdowns
 * @param {string} [props.title='Your order'] panel heading
 * @param {string} [props.emptyHint] text shown when nothing is added
 * @param {function(): void} [props.onSave] saves or places the order; no button without it
 * @param {function(): void} [props.onClear] empties the ticket; no button without it
 * @param {boolean} props.saving true while saving
 * @param {?object} props.savedOrder last saved order, shown as a confirmation
 * @param {boolean} [props.pickup=false] true for a customer pickup order, which changes the wording
 * @returns {JSX.Element} the panel
 */
function TicketPanel({
  ticket,
  actions,
  menuItems = [],
  title = 'Your order',
  emptyHint = 'Choose a size, then add its side and entrees.',
  onSave,
  onClear,
  saving,
  savedOrder,
  pickup = false,
}) {
  const { meals, extras, activeMealId, error } = ticket
  const empty = meals.length === 0 && extras.length === 0
  const incompleteMeal = meals.find((meal) => !mealComplete(meal))
  const sizes = choices(menuItems, 'Size').filter((item) => slotsFor(item.name))
  const sides = choices(menuItems, 'Side')
  const entrees = choices(menuItems, 'Entree')

  /**
   * Finds the item chosen in a dropdown.
   *
   * @param {Array<object>} list items in that dropdown
   * @param {string} id selected value
   * @returns {?object} the item, or null for the empty option
   */
  function pick(list, id) {
    if (!id) return null
    return list.find((item) => String(item.id) === String(id)) || null
  }

  return (
    <section className="order-panel" aria-label={title}>
      <div className="order-panel__head">
        <h2>{title}</h2>
        {onClear && !empty ? (
          <button type="button" className="secondary" onClick={onClear} disabled={saving}>
            Clear
          </button>
        ) : null}
      </div>

      {savedOrder ? (
        <p className="order-saved" role="status">
          {pickup ? 'Pickup order' : 'Order'} #{savedOrder.orderId} {pickup ? 'placed' : 'saved'}.
          {' '}Subtotal {formatMoney(savedOrder.subtotal)}.
          {savedOrder.inventoryUpdated ? ' Inventory for these items was updated.' : ''}
        </p>
      ) : null}

      {empty ? (
        <p className="order-empty">{emptyHint}</p>
      ) : null}

      {meals.map((meal) => {
        const active = meal.id === activeMealId
        return (
          <article
            key={meal.id}
            className={active ? 'meal meal--active' : 'meal'}
          >
            <header className="meal__head">
              <button type="button" className="meal__title" disabled={saving} onClick={() => actions.setActiveMeal(meal.id)}>
                {meal.size.name}
                {active ? ' · adding here' : ''}
              </button>
              <span>{formatMoney(mealPrice(meal))}</span>
            </header>
            <p className="meal__status">{mealStatus(meal)}</p>
            <div className="meal__edit">
              <label className="meal__slot" htmlFor={`meal-${meal.id}-size`}>
                <span>Size</span>
                <select
                  id={`meal-${meal.id}-size`}
                  value={String(meal.size.id)}
                  disabled={saving || sizes.length === 0}
                  onChange={(event) => actions.setMealSize(meal.id, pick(sizes, event.target.value))}
                >
                  {sizes.some((item) => String(item.id) === String(meal.size.id)) ? null : (
                    <option value={String(meal.size.id)}>{meal.size.name}</option>
                  )}
                  {sizes.map((item) => (
                    <option key={item.id} value={String(item.id)}>
                      {item.name} ({formatMoney(item.basePrice)})
                    </option>
                  ))}
                </select>
              </label>
              {Array.from({ length: slotsFor(meal.size.name)?.sides || 0 }, (_, index) => (
                <label className="meal__slot" htmlFor={`meal-${meal.id}-side-${index}`} key={`side-${index}`}>
                  <span>{(slotsFor(meal.size.name)?.sides || 0) > 1 ? `Side ${index + 1}` : 'Side'}</span>
                  <select
                    id={`meal-${meal.id}-side-${index}`}
                    value={meal.sides[index] ? String(meal.sides[index].id) : ''}
                    disabled={saving || sides.length === 0}
                    onChange={(event) => actions.setMealSide(meal.id, index, pick(sides, event.target.value))}
                  >
                    <option value="">{meal.sides[index] ? 'Remove side' : 'Choose a side…'}</option>
                    {sides.map((item) => (
                      <option key={item.id} value={String(item.id)}>{item.name}</option>
                    ))}
                  </select>
                </label>
              ))}
              {Array.from({ length: slotsFor(meal.size.name)?.entrees || 0 }, (_, index) => (
                <label className="meal__slot" htmlFor={`meal-${meal.id}-entree-${index}`} key={`entree-${index}`}>
                  <span>{(slotsFor(meal.size.name)?.entrees || 0) > 1 ? `Entree ${index + 1}` : 'Entree'}</span>
                  <select
                    id={`meal-${meal.id}-entree-${index}`}
                    value={meal.entrees[index] ? String(meal.entrees[index].id) : ''}
                    disabled={saving || entrees.length === 0}
                    onChange={(event) => actions.setMealEntree(meal.id, index, pick(entrees, event.target.value))}
                  >
                    <option value="">{meal.entrees[index] ? 'Remove entree' : 'Choose an entree…'}</option>
                    {entrees.map((item) => (
                      <option key={item.id} value={String(item.id)}>
                        {item.name}{Number(item.basePrice) > 0 ? ` (+${formatMoney(item.basePrice)})` : ''}
                      </option>
                    ))}
                  </select>
                </label>
              ))}
            </div>
            <button type="button" className="secondary" disabled={saving} onClick={() => actions.removeMeal(meal.id)}>
              Remove {meal.size.name}
            </button>
          </article>
        )
      })}

      {extras.length > 0 ? (
        <ul className="order-lines">
          {extras.map((line) => (
            <li key={line.item.id} className="order-line">
              <span className="order-line__name">{line.item.name}</span>
              <span className="order-line__qty">
                <button
                  type="button"
                  className="secondary"
                  disabled={saving}
                  onClick={() => actions.changeExtra(line.item.id, line.quantity - 1)}
                  aria-label={`Decrease ${line.item.name}`}
                >
                  -
                </button>
                {line.quantity}
                <button
                  type="button"
                  className="secondary"
                  disabled={saving}
                  onClick={() => actions.changeExtra(line.item.id, line.quantity + 1)}
                  aria-label={`Increase ${line.item.name}`}
                >
                  +
                </button>
              </span>
              <span className="order-line__price">
                {formatMoney(Number(line.item.basePrice) * line.quantity)}
              </span>
              <button
                type="button"
                className="secondary"
                disabled={saving}
                onClick={() => actions.changeExtra(line.item.id, 0)}
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      ) : null}

      <div className="order-checkout">
        <p className="order-subtotal" aria-live="polite">
          Subtotal (before tax): <strong>{formatMoney(ticketSubtotal(ticket))}</strong>
        </p>

        {onSave ? (
          <>
            {incompleteMeal ? (
              <p className="order-empty" role="status">
                Finish the {incompleteMeal.size.name} ({mealStatus(incompleteMeal).toLowerCase()}) or remove it before {pickup ? 'placing' : 'saving'}.
              </p>
            ) : null}
            <button type="button" onClick={onSave} disabled={saving || empty || Boolean(incompleteMeal)}>
              {pickup ? (saving ? 'Submitting…' : 'Place pickup order') : (saving ? 'Saving…' : 'Save order')}
            </button>
          </>
        ) : null}
      </div>

      {error ? <p className="error" role="alert">{error}</p> : null}
    </section>
  )
}

export default TicketPanel
