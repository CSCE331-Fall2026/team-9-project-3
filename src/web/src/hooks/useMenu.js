/**
 * Loads the menu for any page that shows it.
 * @module hooks/useMenu
 */

import { useEffect, useState } from 'react'
import { fetchMenu } from '../api/menu'

/**
 * Loads the menu once when the page opens. A late reply after the page closes is ignored.
 *
 * @returns {{items: Array<object>, loading: boolean, error: string}} the three states a page renders
 */
export function useMenu() {
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false

    /**
     * Fetches the menu and stores the items or the error message.
     *
     * @returns {Promise<void>}
     */
    async function load() {
      try {
        const data = await fetchMenu()
        if (!cancelled) {
          setItems(data)
          setError('')
        }
      } catch (err) {
        if (!cancelled) {
          setItems([])
          setError(String(err.message || err))
        }
      } finally {
        if (!cancelled) {
          setLoading(false)
        }
      }
    }

    load()
    // If the component unmounts mid-request, ignore the late response.
    return () => {
      cancelled = true
    }
  }, [])

  return { items, loading, error }
}
