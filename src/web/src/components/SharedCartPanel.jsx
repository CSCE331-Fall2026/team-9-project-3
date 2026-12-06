import { useState } from 'react'
import { getCategories, visibleItems } from '../lib/menu'
import { formatMoney } from '../lib/order'
import SharedMealBuilder from './SharedMealBuilder'
import './order.css'
import './sharedCart.css'

// Same list the server allows for a single item.
const SOLD_ALONE = ['Side', 'Appetizer', 'Drink']

function money(amount) {
  return `$${Number(amount).toFixed(2)}`
}

// "Order with friends" box. The host creates a shared cart and gets a code to give out.
// A friend types that code to join the same cart. Everyone in the cart can add menu items,
// and all the items show here. The host can place the whole cart as one pickup order.
function SharedCartPanel({ sharedCart, shared, menuItems, userEmail }) {
  const { cart, loading, creating, closing, error, create, close } = sharedCart
  const [copied, setCopied] = useState(false)
  const [codeInput, setCodeInput] = useState('')
  const [pickedId, setPickedId] = useState('')

  const hosting = Boolean(cart) && !shared.joined
  const placed = shared.cart?.status === 'placed' && shared.cart?.orderId
  const message = error || shared.error

  // Only things that can be bought alone go in this list. Sizes and entrees need a meal,
  // so they are added with the meal form above it.
  const addable = visibleItems(menuItems).filter(
    (item) => item.available && SOLD_ALONE.includes(item.category),
  )
  const addableCategories = getCategories(addable)

  async function copyCode() {
    try {
      await navigator.clipboard.writeText(cart.joinCode)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  async function submitJoin(event) {
    event.preventDefault()
    if (await shared.join(codeInput)) {
      setCodeInput('')
    }
  }

  // You can only remove what you added yourself.
  function isMine(line) {
    return Boolean(userEmail) && (line.addedByEmail || '').toLowerCase() === userEmail.toLowerCase()
  }

  function submitAdd(event) {
    event.preventDefault()
    if (pickedId) {
      shared.addItem(Number(pickedId))
    }
  }

  return (
    <section className="order-panel shared-cart" aria-label="Shared cart">
      <h2>Shared cart</h2>

      {loading ? <p role="status">Checking for your shared cart…</p> : null}

      {!loading && !cart && !shared.joined ? (
        <>
          <p className="shared-cart__hint">
            Separate from My cart. Make a shared cart and give friends the code so you can order together.
          </p>
          <button type="button" onClick={create} disabled={creating}>
            {creating ? 'Creating…' : 'Create shared cart'}
          </button>

          <form className="shared-cart__join" onSubmit={submitJoin}>
            <label htmlFor="join-code">Have a code from a friend?</label>
            <div className="shared-cart__actions">
              <input
                id="join-code"
                value={codeInput}
                onChange={(e) => setCodeInput(e.target.value.toUpperCase())}
                maxLength={8}
                autoComplete="off"
                autoCapitalize="characters"
                placeholder="K7QM4P"
              />
              <button type="submit" disabled={shared.joining}>
                {shared.joining ? 'Joining…' : 'Join cart'}
              </button>
            </div>
          </form>
        </>
      ) : null}

      {shared.joined ? (
        <div aria-live="polite">
          <p className="shared-cart__hint">
            {shared.cart
              ? `You joined ${shared.cart.hostName}'s shared cart. Code:`
              : 'You joined a shared cart. Code:'}
          </p>
          <p className="shared-cart__code">{shared.code}</p>
          <div className="shared-cart__actions">
            <button type="button" className="secondary" onClick={shared.leave}>
              Leave cart
            </button>
          </div>
          {placed ? <PlacedNote cart={shared.cart} /> : (
            <p className="shared-cart__note">No order has been placed yet.</p>
          )}
        </div>
      ) : null}

      {hosting ? (
        <div aria-live="polite">
          <p className="shared-cart__hint">Shared cart is ready (not My cart). Give friends this code:</p>
          <p className="shared-cart__code">{cart.joinCode}</p>
          <div className="shared-cart__actions">
            <button type="button" className="secondary" onClick={copyCode}>
              Copy code
            </button>
            <button type="button" className="secondary" onClick={close} disabled={closing || placed}>
              {closing ? 'Closing…' : 'Close shared cart'}
            </button>
            {copied ? <span role="status">Copied!</span> : null}
          </div>
          {placed ? <PlacedNote cart={shared.cart} /> : (
            <p className="shared-cart__note">No order has been placed yet.</p>
          )}
        </div>
      ) : null}

      {shared.code ? (
        <div>
          <h3>Items in this cart</h3>
          {shared.meals.length === 0 && shared.items.length === 0 ? (
            <p className="shared-cart__note">Nothing added yet.</p>
          ) : (
            <ul className="shared-cart__items" aria-live="polite">
              {shared.meals.map((meal) => (
                <li key={`meal-${meal.id}`}>
                  <div className="shared-cart__line">
                    <strong>{meal.sizeName}</strong>
                    <span className="shared-cart__detail">
                      {[...meal.sideNames, ...meal.entreeNames].join(', ')}
                    </span>
                    <span className="shared-cart__by">
                      added by {meal.addedByName || meal.addedByEmail}
                    </span>
                  </div>
                  <div className="shared-cart__money">
                    <span>{money(meal.price)}</span>
                    {placed || !isMine(meal) ? null : (
                      <button
                        type="button"
                        className="secondary"
                        onClick={() => shared.removeMeal(meal.id)}
                        disabled={shared.removing}
                        aria-label={`Remove ${meal.sizeName} meal`}
                      >
                        Remove
                      </button>
                    )}
                  </div>
                </li>
              ))}
              {shared.items.map((item) => (
                <li key={`item-${item.id}`}>
                  <div className="shared-cart__line">
                    <strong>{item.name} × {item.quantity}</strong>
                    <span className="shared-cart__by">
                      added by {item.addedByName || item.addedByEmail}
                    </span>
                  </div>
                  <div className="shared-cart__money">
                    <span>{money(item.price * item.quantity)}</span>
                    {placed || !isMine(item) ? null : (
                      <button
                        type="button"
                        className="secondary"
                        onClick={() => shared.removeItem(item.id)}
                        disabled={shared.removing}
                        aria-label={`Remove ${item.name}`}
                      >
                        Remove
                      </button>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          )}
          <p className="shared-cart__subtotal">
            <span>Subtotal (before tax)</span>
            <strong>{money(shared.subtotal)}</strong>
          </p>

          {hosting && !placed ? (
            <button
              type="button"
              onClick={() => shared.placeOrder()}
              disabled={shared.placing || shared.adding || shared.removing
                || (shared.meals.length === 0 && shared.items.length === 0)}
            >
              {shared.placing ? 'Placing…' : 'Place group pickup order'}
            </button>
          ) : null}

          {placed ? null : (
            <SharedMealBuilder shared={shared} menuItems={menuItems} />
          )}

          {placed ? null : (
          <form className="shared-cart__add" onSubmit={submitAdd}>
            <label htmlFor="shared-item">Add a side, appetizer or drink on its own</label>
            <div className="shared-cart__actions">
              <select
                id="shared-item"
                value={pickedId}
                onChange={(e) => setPickedId(e.target.value)}
              >
                <option value="">Choose an item…</option>
                {addableCategories.map((category) => (
                  <optgroup key={category} label={category}>
                    {addable
                      .filter((item) => item.category === category)
                      .map((item) => (
                        <option key={item.id} value={item.id}>{item.name}</option>
                      ))}
                  </optgroup>
                ))}
              </select>
              <button type="submit" disabled={!pickedId || shared.adding}>
                {shared.adding ? 'Adding…' : 'Add'}
              </button>
            </div>
          </form>
          )}
          <p className="shared-cart__note">The list refreshes every few seconds.</p>
        </div>
      ) : null}

      {message ? <p className="error" role="alert">{message}</p> : null}
    </section>
  )
}

function PlacedNote({ cart }) {
  return (
    <p className="order-saved" role="status">
      Group pickup order #{cart.orderId} placed.
      {cart.orderSubtotal == null ? '' : ` Subtotal ${formatMoney(cart.orderSubtotal)}.`}
    </p>
  )
}

export default SharedCartPanel
