import { apiGet } from './client'

// The latest pickup tickets for the cashier, newest first. A placed shared cart is one ticket.
// Each ticket: { orderId, group, customerName, joinCode, status, minutesAgo, subtotal, lines }.
export function fetchTickets(token) {
  return apiGet('/api/cashier/tickets', token)
}
