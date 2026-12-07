/**
 * Reads the API health route for the status page.
 * @module api/health
 */

import { apiGet } from './client'

/**
 * Asks whether the API is up and can reach the database. No sign-in needed.
 *
 * @returns {Promise<{status: string, database: string, message: (string|undefined)}>} `database` is
 *   `"connected"` when healthy
 * @throws {Error} when the API is down or the database check fails (503)
 */
export function fetchHealth() {
  return apiGet('/api/health')
}
