/**
 * One cashier pickup ticket.
 * @module components/TicketCard
 */

import { formatMoney } from '../lib/order'
import { timeAgo } from '../lib/sales'
import './tickets.css'

/**
 * Shows one pickup order as a card. A group order is one card with every person's lines on it.
 * The lines are a table with a caption and row headers so a screen reader reads each item with
 * who added it and its price.
 *
 * @param {{ticket: {orderId: number, group: boolean, customerName: string, joinCode: ?string, minutesAgo: number, subtotal: number, lines: Array<{name: string, detail: string, quantity: number, price: number, addedBy: string}>}}} props
 *   the ticket from the API
 * @returns {JSX.Element} the card
 */
function TicketCard({ ticket }) {
  const heading = ticket.group
    ? `Group order #${ticket.orderId}`
    : `Pickup order #${ticket.orderId}`
  const who = ticket.group
    ? `Host: ${ticket.customerName} · Code ${ticket.joinCode}`
    : `Customer: ${ticket.customerName}`

  return (
    <article className={ticket.group ? 'ticket ticket--group' : 'ticket'}>
      <header className="ticket__head">
        <h2>{heading}</h2>
        {ticket.group ? <span className="pill ok">Group</span> : null}
      </header>
      <p className="ticket__meta">{who} · {timeAgo(ticket.minutesAgo)}</p>

      <table className="ticket__lines">
        <caption className="ticket__caption">Items on order #{ticket.orderId}</caption>
        <thead>
          <tr>
            <th scope="col">Item</th>
            <th scope="col">Added by</th>
            <th scope="col">Price</th>
          </tr>
        </thead>
        <tbody>
          {ticket.lines.map((line, index) => (
            <tr key={index}>
              <th scope="row">
                {line.quantity > 1 ? `${line.name} × ${line.quantity}` : line.name}
                {line.detail ? <span className="ticket__detail">{line.detail}</span> : null}
              </th>
              <td>{line.addedBy}</td>
              <td>{formatMoney(line.price)}</td>
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr>
            <th scope="row" colSpan={2}>Subtotal (before tax)</th>
            <td>{formatMoney(ticket.subtotal)}</td>
          </tr>
        </tfoot>
      </table>
    </article>
  )
}

export default TicketCard
