import { useState } from 'react'
import { formatMoney } from '../lib/order'
import { addItem, emptyTicket, isMealSize, mealComplete, mealPrice, mealStatus, slotsFor, toOrderPayload } from '../lib/ticket'
import { useAuth } from '../auth/AuthContext'
import MenuGrid from '../components/MenuGrid'
import SharedCartPanel from '../components/SharedCartPanel'
import TicketPanel from '../components/TicketPanel'
import { useCart } from '../hooks/useCart'
import { useMenu } from '../hooks/useMenu'
import { useSharedCart } from '../hooks/useSharedCart'
import { useSharedCartItems } from '../hooks/useSharedCartItems'

function CustomerMenu() {
  const { user, token, logout } = useAuth()
  const { items, loading, error } = useMenu()
  const cart = useCart(user?.email, token)
  const sharedCart = useSharedCart(token)
  const shared = useSharedCartItems(token, sharedCart.cart)
  const [draft, setDraft] = useState(null)
  const [sharedError, setSharedError] = useState('')
  const open = shared.cart?.status === 'open'
  const activeDraft = open && draft?.code === shared.cart.joinCode ? draft.ticket : null
  const meal = activeDraft?.meals[0]

  function addToShared(item) {
    setSharedError('')
    if (isMealSize(item)) {
      if (meal) {
        setSharedError('Finish or cancel your meal before choosing another size.')
        return
      }
      setDraft({ code: shared.cart.joinCode, ticket: addItem(emptyTicket(), item) })
      return
    }
    if (item.category === 'Entree' || (item.category === 'Side' && meal &&
      meal.sides.length < slotsFor(meal.size.name).sides)) {
      const next = addItem(activeDraft || emptyTicket(), item)
      if (next.error) {
        setSharedError(next.error)
      } else {
        setDraft({ code: shared.cart.joinCode, ticket: next })
      }
      return
    }
    shared.update('items', { menuItemId: item.id })
  }

  async function saveSharedMeal() {
    const [selection] = toOrderPayload(activeDraft).meals
    if (await shared.update('meals', selection)) setDraft(null)
  }

  const draftPanel = meal ? (
    <div className="meal">
      <h3>Build a shared {meal.size.name}</h3>
      <p role="status">{mealStatus(meal)} · {formatMoney(mealPrice(meal))}</p>
      <ul>
        {[...meal.sides, ...meal.entrees].map((item, index) => (
          <li key={index}>{item.name}</li>
        ))}
      </ul>
      <div className="shared-cart__actions">
        <button type="button" disabled={shared.busy || !mealComplete(meal)} onClick={saveSharedMeal}>
          Add meal to shared cart
        </button>
        <button type="button" className="secondary" disabled={shared.busy} onClick={() => {
          setDraft(null)
          setSharedError('')
        }}>
          Cancel meal
        </button>
      </div>
    </div>
  ) : null

  const actions = {
    removeSide: cart.removeSide,
    removeEntree: cart.removeEntree,
    removeMeal: cart.removeMeal,
    setActiveMeal: cart.setActiveMeal,
    changeExtra: cart.changeExtra,
  }

  return (
    <main className="page">
      <header className="header">
        <p className="brand">Team 9 · Panda Express</p>
        <h1>Our Menu</h1>
        <p className="lede">
          Start with a size. Then add the side and entrees that come with it. Signed in as {user?.name}.
        </p>
        {user && user.canPlacePickup === false ? (
          <p className="error" role="alert">
            This sign-in is too old to place a pickup order. Sign out and sign in again with Google.
          </p>
        ) : null}
        <div className="actions">
          <button type="button" className="secondary" onClick={logout} disabled={cart.saving || shared.busy}>Sign out</button>
        </div>
      </header>

      <TicketPanel
        ticket={cart.ticket}
        actions={actions}
        title="My cart"
        emptyHint="Your personal cart is empty. Browse below, pick a size, then add its side and entrees."
        onClear={cart.clearCart}
        onSave={cart.save}
        saving={cart.saving}
        savedOrder={cart.savedOrder}
        pickup
      />

      <SharedCartPanel
        sharedCart={sharedCart}
        shared={shared}
        draft={draftPanel}
        canCheckout={user?.canPlacePickup && !meal}
      />

      <section className="menu" aria-labelledby="browse-heading">
        <h2 id="browse-heading" className="menu-section__title">Browse</h2>
        <p className="menu-section__hint">
          {open
            ? 'Use the Shared cart buttons to choose a meal size, sides, entrées, or extras.'
            : 'Choose a meal size, then add its side and entrées.'}
        </p>
        {open && meal ? (
          <p role="status">
            Shared {meal.size.name} · {mealStatus(meal)}.{' '}
            <a href="#shared-cart-heading">Review your shared meal</a>
          </p>
        ) : null}
        {open && sharedError ? <p className="error" role="alert">{sharedError}</p> : null}
        {loading ? <p role="status">Loading menu…</p> : null}
        {error ? <p className="error" role="alert">{error}</p> : null}
        {!loading && !error && items.length === 0 ? <p>No menu items available.</p> : null}
        {items.length > 0 ? (
          <MenuGrid
            items={items}
            variant="customer"
            onAdd={cart.addItem}
            addDisabled={cart.saving}
            onAddShared={open ? addToShared : undefined}
            sharedDisabled={shared.busy}
          />
        ) : null}
      </section>
    </main>
  )
}

export default CustomerMenu
