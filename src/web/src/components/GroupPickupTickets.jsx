import { useEffect, useState } from 'react'
import { apiGet } from '../api/client'
import { formatMoney } from '../lib/order'
import './order.css'

function GroupPickupTickets({ token }) {
  const [tickets, setTickets] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    let active = true
    apiGet('/api/cashier/group-orders', token)
      .then((orders) => {
        if (active) {
          setTickets(orders)
          setError('')
        }
      })
      .catch((err) => {
        if (active) setError(err.message)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [token, revision])

  return (
    <section className="order-panel" aria-labelledby="group-pickup-heading">
      <div className="order-panel__head">
        <h2 id="group-pickup-heading">Group pickups</h2>
        <button type="button" className="secondary" onClick={() => {
          setLoading(true)
          setRevision((current) => current + 1)
        }} disabled={loading}>
          Refresh group pickups
        </button>
      </div>
      {loading ? <p role="status">Loading group pickups…</p> : null}
      {error ? <p className="error" role="alert">{error}</p> : null}
      {!loading && !error && tickets.length === 0 ? <p>No group pickups placed.</p> : null}
      {tickets.map((ticket) => (
        <details key={ticket.orderId} className="meal">
          <summary>
            Pickup #{ticket.orderId} · {ticket.hostName || 'Group order'} · {formatMoney(ticket.subtotal)}
          </summary>
          <ul>
            {ticket.items.map((item, index) => (
              <li key={index}>
                {item.category === 'Size' ? <strong>{item.name}</strong> : item.name} × {item.quantity}
                {' · '}{formatMoney(item.total)}
              </li>
            ))}
          </ul>
        </details>
      ))}
    </section>
  )
}

export default GroupPickupTickets
