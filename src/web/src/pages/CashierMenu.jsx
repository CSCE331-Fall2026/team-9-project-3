/**
 * Cashier order screen at `/cashier/menu`.
 * @module pages/CashierMenu
 */

import { useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import AppBar, { CASHIER_LINKS } from '../components/AppBar'
import MenuGrid from '../components/MenuGrid'
import TicketPanel from '../components/TicketPanel'
import { useMenu } from '../hooks/useMenu'
import { useOrder } from '../hooks/useOrder'
import { usePageTitle } from '../lib/usePageTitle'

/**
 * Lets a cashier ring up meals the same way a customer builds them, then save the order.
 * The current order is on the left and a searchable compact menu on the right. Search matches
 * item names, ignoring case.
 *
 * @returns {JSX.Element} the page
 */
function CashierMenu() {
  const { token, user, logout } = useAuth()
  usePageTitle('Cashier menu · Panda Express')
  const { items, loading, error } = useMenu()
  const order = useOrder(token)
  const [query, setQuery] = useState('')
  const actions = {
    removeSide: order.removeSide,
    removeEntree: order.removeEntree,
    removeMeal: order.removeMeal,
    setActiveMeal: order.setActiveMeal,
    setMealSize: order.setMealSize,
    setMealSide: order.setMealSide,
    setMealEntree: order.setMealEntree,
    changeExtra: order.changeExtra,
  }

  const needle = query.trim().toLowerCase()
  const matches = needle
    ? items.filter((item) => item.name.toLowerCase().includes(needle))
    : items

  return (
    <>
    <AppBar links={CASHIER_LINKS} name={user?.name} onSignOut={logout} busy={order.saving} />
    <main className="page wide">
      <header className="page-head">
        <h1>Menu</h1>
        <p className="lede">Start with a size, then its side and entrees. Change any of them in the order before you save it.</p>
      </header>

      <div className="counter-layout">
      <TicketPanel
        ticket={order.ticket}
        actions={actions}
        menuItems={items}
        title="Current order"
        emptyHint="Choose a size, then add its side and entrees. Apps and drinks are extra."
        onClear={order.clear}
        onSave={order.save}
        saving={order.saving}
        savedOrder={order.savedOrder}
      />

      <section className="menu">
        <input
          type="search"
          className="menu-search"
          placeholder="Search items…"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          aria-label="Search menu items"
        />
        {loading ? <p role="status">Loading menu…</p> : null}
        {error ? <p className="error" role="alert">{error}</p> : null}
        {!loading && !error && matches.length === 0 ? <p>No matching items.</p> : null}
        {matches.length > 0 ? (
          <MenuGrid items={matches} variant="cashier" onAdd={order.addItem} />
        ) : null}
      </section>
      </div>
    </main>
    </>
  )
}

export default CashierMenu
