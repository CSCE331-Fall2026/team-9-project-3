import { useEffect, useRef, useState } from 'react'
import { fetchSharedCart, joinSharedCart, updateSharedCart } from '../api/sharedCarts'
import { clearJoinedSharedCartCode } from '../lib/sessionCleanup'

const STORAGE_KEY = 'team9.pos.sharedCartCode'
const POLL_MS = 5000

function readSavedCode() {
  try {
    return localStorage.getItem(STORAGE_KEY) || ''
  } catch {
    return ''
  }
}

function saveCode(code) {
  try {
    if (code) {
      localStorage.setItem(STORAGE_KEY, code)
    } else {
      clearJoinedSharedCartCode()
    }
  } catch {
    // The cart stays usable in memory when storage is blocked.
  }
}

export function useSharedCartItems(token, hostedCart) {
  const [joinedCode, setJoinedCode] = useState(readSavedCode)
  const [snapshot, setSnapshot] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [refreshError, setRefreshError] = useState(null)
  const mutation = useRef({ running: false, version: 0 })
  const code = joinedCode || hostedCart?.joinCode || ''
  const cart = snapshot?.joinCode === code ? snapshot : joinedCode ? null : hostedCart

  useEffect(() => {
    if (!token || !code) return

    const poll = { fetching: false, cancelled: false }

    async function refresh() {
      if (poll.fetching || mutation.current.running) return
      poll.fetching = true
      const { version } = mutation.current
      try {
        const found = await fetchSharedCart(code, token)
        if (!poll.cancelled && version === mutation.current.version) {
          setSnapshot(found)
          setRefreshError(null)
        }
      } catch (err) {
        if (!poll.cancelled && version === mutation.current.version) {
          if (joinedCode && err.status === 404) {
            saveCode('')
            setJoinedCode('')
            setError(err.message)
          } else {
            setRefreshError({ code, message: err.message })
          }
        }
      } finally {
        poll.fetching = false
      }
    }

    refresh()
    const timer = setInterval(refresh, POLL_MS)
    return () => {
      poll.cancelled = true
      clearInterval(timer)
    }
  }, [token, code, joinedCode])

  async function run(request) {
    if (mutation.current.running) return false
    mutation.current.running = true
    mutation.current.version += 1
    setBusy(true)
    setError('')
    try {
      const result = await request()
      setSnapshot(result)
      setRefreshError(null)
      return true
    } catch (err) {
      setError(err.message)
      return false
    } finally {
      mutation.current.running = false
      setBusy(false)
    }
  }

  function join(enteredCode) {
    return run(async () => {
      const found = await joinSharedCart(enteredCode.trim(), token)
      saveCode(found.joinCode)
      setJoinedCode(found.joinCode)
      return found
    })
  }

  function leave() {
    mutation.current.version += 1
    saveCode('')
    setJoinedCode('')
    setSnapshot(null)
    setError('')
  }

  return {
    cart,
    joined: Boolean(joinedCode),
    busy,
    error: error || (refreshError?.code === code ? refreshError.message : ''),
    join,
    leave,
    update: (action, body = {}) => run(() => updateSharedCart(code, action, body, token)),
  }
}
