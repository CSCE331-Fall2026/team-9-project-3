/**
 * Saves cashier orders and customer pickup orders.
 * @module api/orders
 */

import { apiPost } from './client'

/**
 * Saves a cashier's in-store order. Meals and extra items are priced on the server.
 *
 * @param {{meals: Array<{sizeId: number, sideIds: number[], entreeIds: number[]}>, items: Array<{menuItemId: number, quantity: number}>}} payload
 *   order built by `toOrderPayload` in lib/ticket.js
 * @param {string} token cashier session token
 * @returns {Promise<{orderId: number, subtotal: number, lineCount: number, inventoryUpdated: boolean}>} the saved order
 * @throws {Error} with the API's message, for example when a meal is missing an entree
 */
export function saveOrder(payload, token) {
  return apiPost('/api/orders', payload, token)
}

/**
 * Places a customer's My cart as a personal pickup order.
 *
 * @param {object} payload same shape as {@link saveOrder}
 * @param {string} token customer session token
 * @returns {Promise<{orderId: number, subtotal: number, lineCount: number, inventoryUpdated: boolean}>} the saved order
 * @throws {Error} with the API's message
 */
export function savePickupOrder(payload, token) {
  return apiPost('/api/customer/orders', payload, token)
}
