/**
 * Customer menu at `/menu`: My cart, the shared cart, and the picture menu.
 * @module pages/CustomerMenu
 */

import { useAuth } from '../auth/AuthContext'
import AppBar from '../components/AppBar'
import MenuGrid from '../components/MenuGrid'
import SharedCartPanel from '../components/SharedCartPanel'
import TicketPanel from '../components/TicketPanel'
import { useCart } from '../hooks/useCart'
import { useMenu } from '../hooks/useMenu'
import { useSharedCart } from '../hooks/useSharedCart'
import { useSharedCartItems } from '../hooks/useSharedCartItems'
import { usePageTitle } from '../lib/usePageTitle'

/**
 * Shows My cart and the Shared cart side by side with the picture menu. Items go to My cart;
 * while a shared cart is open, sides, appetizers, and drinks can also go straight into it. Warns
 * when an old sign-in cannot place pickup orders.
 *
 * @returns {JSX.Element} the page
 */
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
    setMealSize: cart.setMealSize,
    setMealSide: cart.setMealSide,
    setMealEntree: cart.setMealEntree,
    changeExtra: cart.changeExtra,
  }

  return (
    <>
    <AppBar name={user?.name} onSignOut={logout} busy={cart.saving} />
    <main className="page wide">
      <header className="page-head">
        <h1>Our Menu</h1>
        <p className="lede">
          Start with a size, then its side and entrees. Change any of them in the cart before you place the order.
        </p>
        {user && user.canPlacePickup === false ? (
          <p className="error" role="alert">
            This sign-in is too old to place a pickup order. Sign out and sign in again with Google.
          </p>
        ) : null}
      </header>

      <div className="customer-layout">
      <div className="cart-stack">
        <TicketPanel
          ticket={cart.ticket}
          actions={actions}
          menuItems={items}
          title="My cart"
          emptyHint="Your personal cart is empty. Browse the menu, pick a size, then add its side and entrees."
          onClear={cart.clearCart}
          onSave={cart.save}
          saving={cart.saving}
          savedOrder={cart.savedOrder}
          pickup
        />
        <SharedCartPanel sharedCart={sharedCart} shared={shared} menuItems={items} userEmail={user?.email} />
      </div>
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
      </div>
    </main>
    </>
  )
}

export default CustomerMenu
