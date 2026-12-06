import { useState } from 'react'
import { formatMoney } from '../lib/order'
import './order.css'
import './sharedCart.css'

function SharedCartPanel({ sharedCart, shared, draft, canCheckout }) {
  const { loading, creating, create } = sharedCart
  const { cart, joined, busy, join, leave, update } = shared
  const [copyMessage, setCopyMessage] = useState('')
  const [codeInput, setCodeInput] = useState('')
  const open = cart?.status === 'open'
  const placed = cart?.status === 'placed'
  const unavailable = open && cart.items.some((item) => !item.orderable)
  const message = sharedCart.error || shared.error

  async function copyCode() {
    try {
      await navigator.clipboard.writeText(cart.joinCode)
      setCopyMessage('Code copied.')
    } catch {
      setCopyMessage('Could not copy. Select the code to copy it manually.')
    }
  }

  async function submitJoin(event) {
    event.preventDefault()
    if (await join(codeInput)) setCodeInput('')
  }

  return (
    <section className="order-panel shared-cart" aria-labelledby="shared-cart-heading">
      <h2 id="shared-cart-heading">Shared cart</h2>
      {loading || (joined && !cart) ? <p role="status">Loading shared cart…</p> : null}

      {!loading && !joined && !open ? (
        <div className="shared-cart__start">
          <button type="button" onClick={create} disabled={creating || busy}>
            {creating ? 'Creating…' : 'Create shared cart'}
          </button>
          <form className="shared-cart__join" onSubmit={submitJoin}>
            <label htmlFor="join-code">Have a code from a friend?</label>
            <div className="shared-cart__actions">
              <input
                id="join-code"
                value={codeInput}
                onChange={(event) => setCodeInput(event.target.value.toUpperCase())}
                maxLength={8}
                autoComplete="off"
                autoCapitalize="characters"
                required
              />
              <button type="submit" disabled={busy || creating}>Join cart</button>
            </div>
          </form>
        </div>
      ) : null}

      <div role="status">
        {placed ? (
          <p className="order-saved">
            Group pickup order #{cart.orderId} placed. Subtotal {formatMoney(cart.subtotal)}.
          </p>
        ) : null}
      </div>

      {open ? (
        <>
          <p className="shared-cart__hint">
            {cart.host ? 'Share this code with friends.' : `Joined ${cart.hostName || 'your friend'}’s cart.`}
          </p>
          <p className="shared-cart__code">{cart.joinCode}</p>
          <div className="shared-cart__actions">
            {cart.host ? (
              <button type="button" className="secondary" onClick={copyCode}>Copy code</button>
            ) : null}
            <span role="status">{copyMessage}</span>
          </div>

          <h3>Items in this cart</h3>
          {cart.items.length === 0 ? <p>Nothing added yet.</p> : (
            <ul className="shared-cart__items">
              {cart.items.map((item) => (
                <li key={item.id}>
                  <div>
                    <strong>{item.name} × {item.quantity}</strong> · {formatMoney(item.total)}
                    {item.choices.length > 0 ? <div>{item.choices.join(', ')}</div> : null}
                    <div className="shared-cart__by">Added by {item.addedByName || 'a group member'}</div>
                    {!item.orderable ? <div>Remove this item to place the order.</div> : null}
                  </div>
                  {item.removable ? (
                    <button
                      type="button"
                      className="secondary"
                      disabled={busy}
                      onClick={() => update('remove', { lineId: item.id })}
                      aria-label={`Remove ${item.name} added by ${item.addedByName || 'a group member'}`}
                    >
                      Remove
                    </button>
                  ) : null}
                </li>
              ))}
            </ul>
          )}
          <p className="order-subtotal" aria-live="polite">
            Subtotal (before tax) <strong>{formatMoney(cart.subtotal)}</strong>
          </p>
          {draft}
          {cart.host ? (
            <button
              type="button"
              onClick={() => update('checkout')}
              disabled={busy || !canCheckout || unavailable || cart.items.length === 0}
            >
              Place group pickup order
            </button>
          ) : <p>The host will place the group order.</p>}
        </>
      ) : null}

      {joined ? (
        <button type="button" className="secondary" onClick={leave} disabled={busy}>Leave cart</button>
      ) : null}
      {message ? <p className="error" role="alert">{message}</p> : null}
    </section>
  )
}

export default SharedCartPanel
