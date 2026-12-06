import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import TicketCard from '../components/TicketCard'
import { useTickets } from '../hooks/useTickets'
import { usePageTitle } from '../lib/usePageTitle'
import '../components/tickets.css'

// Pickup tickets for the cashier. A shared cart the host placed is one group ticket,
// so the group is rung up once. A personal pickup order is its own ticket.
export default function CashierTickets() {
  const { token, logout } = useAuth()
  usePageTitle('Pickup tickets · Panda Express')
  const { tickets, loading, error, refresh } = useTickets(token)

  return (
    <main className="page tickets-page">
      <header className="header">
        <p className="brand">Team 9 · Panda Express POS</p>
        <h1>Pickup tickets</h1>
        <p className="lede">
          Newest first. A group order shows as one ticket with every person&apos;s items.
          This page checks for new orders every 15 seconds.
        </p>
        <div className="actions">
          <Link className="text-link" to="/cashier">Cashier home</Link>
          <button type="button" className="secondary" onClick={refresh}>Refresh</button>
          <button type="button" className="secondary" onClick={logout}>Sign out</button>
        </div>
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
  )
}
