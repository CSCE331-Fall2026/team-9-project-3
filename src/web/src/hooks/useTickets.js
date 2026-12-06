import { useEffect, useState } from 'react'
import { fetchTickets } from '../api/tickets'

// Checks for new pickup orders every 15 seconds, so a placed group order shows up on its own.
const POLL_MS = 15000

// Pickup tickets for the cashier. refresh() asks the API right away.
export function useTickets(token) {
  const [tickets, setTickets] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [refreshCount, setRefreshCount] = useState(0)

  useEffect(() => {
    let cancelled = false

    async function load() {
      try {
        const data = await fetchTickets(token)
        if (!cancelled) {
          setTickets(Array.isArray(data) ? data : [])
          setError('')
        }
      } catch (err) {
        if (!cancelled) {
          setError(String(err.message || err))
        }
      } finally {
        if (!cancelled) {
          setLoading(false)
        }
      }
    }

    load()
    const timer = setInterval(load, POLL_MS)
    // Stop polling when the page closes, and ignore an answer that comes back late.
    return () => {
      cancelled = true
      clearInterval(timer)
    }
  }, [token, refreshCount])

  function refresh() {
    setRefreshCount((count) => count + 1)
  }

  return { tickets, loading, error, refresh }
}
