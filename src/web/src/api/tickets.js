/**
 * Loads cashier pickup tickets.
 * @module api/tickets
 */

import { apiGet } from './client'

/**
 * Loads the latest pickup tickets for the cashier, newest first. A placed shared cart is one ticket.
 *
 * @param {string} token cashier session token
 * @returns {Promise<Array<{orderId: number, group: boolean, customerName: string, joinCode: ?string, status: string, minutesAgo: number, subtotal: number, lines: Array<object>}>>} up to 20 tickets
 * @throws {Error} with the API's message, such as a 403 for a manager
 */
export function fetchTickets(token) {
  return apiGet('/api/cashier/tickets', token)
}
