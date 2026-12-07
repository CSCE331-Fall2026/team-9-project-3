/**
 * Cashier pickup tickets screen at `/cashier/tickets`.
 * @module pages/CashierTickets
 */

import { useAuth } from '../auth/AuthContext'
import AppBar, { CASHIER_LINKS } from '../components/AppBar'
import TicketCard from '../components/TicketCard'
import { useTickets } from '../hooks/useTickets'
import { usePageTitle } from '../lib/usePageTitle'
import '../components/tickets.css'

/**
 * Lists pickup tickets, newest first. A shared cart the host placed is one group ticket, so the
 * group is rung up once; a personal pickup order is its own ticket. Checks for new orders every
 * 15 seconds, and Refresh checks right away.
 *
 * @returns {JSX.Element} the page
 */
export default function CashierTickets() {
  const { token, user, logout } = useAuth()
  usePageTitle('Pickup tickets · Panda Express')
  const { tickets, loading, error, refresh } = useTickets(token)

  return (
    <>
    <AppBar links={CASHIER_LINKS} name={user?.name} onSignOut={logout} />
    <main className="page tickets-page">
      <header className="page-head">
        <h1>Pickup tickets</h1>
        <p className="lede">
          Newest first. A group order shows as one ticket with every person&apos;s items.
          This page checks for new orders every 15 seconds.
        </p>
        <button type="button" className="secondary" onClick={refresh}>Refresh</button>
      </header>

      <section aria-label="Pickup tickets" aria-busy={loading}>
        {loading ? <p role="status">Loading tickets…</p> : null}
        {error ? <p className="error" role="alert">{error} Use Refresh to try again.</p> : null}
        {!loading && !error && tickets.length === 0 ? (
          <p role="status">No pickup orders yet.</p>
        ) : null}
        <div className="tickets-list">
          {tickets.map((ticket) => (
            <TicketCard key={ticket.orderId} ticket={ticket} />
          ))}
        </div>
      </section>
    </main>
    </>
  )
}
