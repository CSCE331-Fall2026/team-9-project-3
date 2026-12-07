/**
 * Loads the manager's sales summary.
 * @module hooks/useSalesSummary
 */

import { useEffect, useState } from 'react'
import { fetchSalesSummary } from '../api/sales'

/**
 * Loads the sales summary for the chosen window. Changing `days` or calling `refresh()` asks
 * the API again, so the numbers always come from the database. An answer for an old window is ignored.
 *
 * @param {0|1|7|30} days window length; 0 is all order history
 * @param {string} token manager session token
 * @returns {{summary: ?object, loading: boolean, error: string, refresh: function(): void}} the summary state
 */
export function useSalesSummary(days, token) {
  const [summary, setSummary] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [refreshCount, setRefreshCount] = useState(0)

  useEffect(() => {
    let cancelled = false

    /**
     * Fetches the summary and stores it, or clears it and stores the error.
     *
     * @returns {Promise<void>}
     */
    async function load() {
      setLoading(true)
      setError('')
      try {
        const data = await fetchSalesSummary(days, token)
        if (!cancelled) {
          setSummary(data)
        }
      } catch (err) {
        if (!cancelled) {
          setSummary(null)
          setError(String(err.message || err))
        }
      } finally {
        if (!cancelled) {
          setLoading(false)
        }
      }
    }

    load()
    // If the window changes mid-request, ignore the old answer.
    return () => {
      cancelled = true
    }
  }, [days, token, refreshCount])

  /**
   * Asks the API again right away.
   *
   * @returns {void}
   */
  function refresh() {
    setRefreshCount((count) => count + 1)
  }

  return { summary, loading, error, refresh }
}
