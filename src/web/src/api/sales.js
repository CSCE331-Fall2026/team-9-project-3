/**
 * Loads the manager sales summary.
 * @module api/sales
 */

import { apiGet } from './client'

/**
 * Loads the manager sales summary for a time window.
 *
 * @param {0|1|7|30} days window length in days; 0 is all order history
 * @param {string} token manager session token
 * @returns {Promise<{days: number, orderCount: number, salesTotal: number, averageOrder: number, recentOrders: Array<object>, daily: Array<object>}>} the summary
 * @throws {Error} with the API's message, such as a 403 for a cashier
 */
export function fetchSalesSummary(days, token) {
  return apiGet(`/api/manager/sales-summary?days=${days}`, token)
}
