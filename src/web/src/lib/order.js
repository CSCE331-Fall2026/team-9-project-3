/**
 * Money helpers for simple order lines and cart totals.
 * @module lib/order
 */

/**
 * Works out the price of one order line.
 *
 * @param {{item: {basePrice: (number|string)}, quantity: number}} line item and how many
 * @returns {number} unit price times quantity, in dollars
 */
export function lineTotal(line) {
  return Number(line.item.basePrice) * line.quantity
}

/**
 * Adds up the running subtotal before tax for a list of lines.
 *
 * @param {Array<{item: object, quantity: number}>} lines order lines
 * @returns {number} subtotal in dollars, not rounded
 */
export function orderSubtotal(lines) {
  let total = 0
  for (const line of lines) {
    total = total + lineTotal(line)
  }
  return total
}

/**
 * Formats an amount as US dollars with two decimals and thousands separators.
 *
 * @param {number|string} amount dollars
 * @returns {string} for example "$12.50" or "$662,091.00"
 */
export function formatMoney(amount) {
  return Number(amount).toLocaleString('en-US', { style: 'currency', currency: 'USD' })
}
