import { useAuth } from '../auth/AuthContext'
import MenuGrid from '../components/MenuGrid'
import SharedCartPanel from '../components/SharedCartPanel'
import TicketPanel from '../components/TicketPanel'
import { useCart } from '../hooks/useCart'
import { useMenu } from '../hooks/useMenu'
import { useSharedCart } from '../hooks/useSharedCart'
import { useSharedCartItems } from '../hooks/useSharedCartItems'
import { usePageTitle } from '../lib/usePageTitle'

function CustomerMenu() {
  const { user, token, logout } = useAuth()
  usePageTitle('Menu · Panda Express')
  const { items, loading, error } = useMenu()
  const cart = useCart(user?.email, token)
  const sharedCart = useSharedCart(token)
  const shared = useSharedCartItems(token, sharedCart.cart?.joinCode)
  const sharedOpen = shared.cart?.status === 'open' && Boolean(shared.code)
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
          <button type="button" className="secondary" onClick={logout} disabled={cart.saving}>Sign out</button>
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

      <SharedCartPanel sharedCart={sharedCart} shared={shared} menuItems={items} userEmail={user?.email} />

      <section className="menu" aria-labelledby="browse-heading">
        <h2 id="browse-heading" className="menu-section__title">Browse</h2>
        <p className="menu-section__hint">
          Pictures of each item. Add a size, side, and entrees to My cart. With a shared cart open,
          sides, appetizers, and drinks can also go straight into that cart.
        </p>
        {loading ? <p role="status">Loading menu…</p> : null}
        {error ? <p className="error" role="alert">{error}</p> : null}
        {!loading && !error && items.length === 0 ? <p>No menu items available.</p> : null}
        {items.length > 0 ? (
          <MenuGrid
            items={items}
            variant="customer"
            onAdd={cart.addItem}
            addDisabled={cart.saving}
            onAddShared={sharedOpen ? (item) => shared.addItem(item.id) : undefined}
            sharedDisabled={shared.adding}
          />
        ) : null}
      </section>
    </main>
  )
}

export default CustomerMenu
