/**
 * Session state for the whole app. Keeps the session token in localStorage under
 * `team9.pos.session`, checks it with `/api/auth/me` on load, and exposes sign-in and sign-out.
 * @module auth/AuthContext
 */

import { createContext, useContext, useEffect, useMemo, useState } from 'react'
import { clearCustomerCartState } from '../lib/sessionCleanup'

/**
 * Base URL of the API, the same value as `api/client.js`.
 */
const API_BASE = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '')
/**
 * localStorage key that holds the session token.
 */
const STORAGE_KEY = 'team9.pos.session'

/**
 * React context that holds the value built by {@link AuthProvider}.
 */
const AuthContext = createContext(null)

/**
 * Provides the session to every component below it. On load (and whenever the token
 * changes) it asks the API who the token belongs to; an expired or invalid token is removed and
 * its message is kept in `error` for the sign-in page.
 *
 * @param {{children: React.ReactNode}} props the app to wrap
 * @returns {JSX.Element} the context provider
 */
export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem(STORAGE_KEY) || '')
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(Boolean(localStorage.getItem(STORAGE_KEY)))
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false

    /**
     * Checks the stored token with `/api/auth/me` and sets `user`, or clears the token on failure.
     * Ignores the result if the effect was cleaned up first.
     *
     * @returns {Promise<void>}
     */
    async function restore() {
      if (!token) {
        setUser(null)
        setLoading(false)
        return
      }

      setLoading(true)
      try {
        const res = await fetch(`${API_BASE}/api/auth/me`, {
          headers: { Authorization: `Bearer ${token}` },
        })
        const body = await res.json().catch(() => ({}))
        if (!res.ok) {
          throw new Error(body.error || 'Session expired. Please sign in again.')
        }
        if (!cancelled) {
          setUser(body.user)
          setError('')
        }
      } catch (err) {
        if (!cancelled) {
          localStorage.removeItem(STORAGE_KEY)
          setToken('')
          setUser(null)
          setError(String(err.message || err))
        }
      } finally {
        if (!cancelled) {
          setLoading(false)
        }
      }
    }

    restore()
    return () => {
      cancelled = true
    }
  }, [token])

  const value = useMemo(() => ({
    apiBase: API_BASE,
    token,
    user,
    loading,
    error,
    setError,
    /**
     * Exchanges a Google ID token for our session token, stores it, and sets the user.
     *
     * @param {string} idToken credential from the Google button
     * @param {boolean} [customer=false] true for customer sign-in, false for employees
     * @returns {Promise<object>} the signed-in user
     * @throws {Error} with the API's message, such as an email that is not an employee
     * @memberof AuthProvider
     */
    async loginWithGoogleIdToken(idToken, customer = false) {
      setError('')
      const res = await fetch(`${API_BASE}/api/auth/${customer ? 'customer/' : ''}google`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ idToken }),
      })
      const body = await res.json().catch(() => ({}))
      if (!res.ok) {
        throw new Error(body.error || 'Google sign-in failed.')
      }
      localStorage.setItem(STORAGE_KEY, body.token)
      setToken(body.token)
      setUser(body.user)
      return body.user
    },
    /**
     * Signs out in this browser only: clears the saved carts and the token. An open shared
     * cart stays open for everyone else.
     *
     * @returns {void}
     * @memberof AuthProvider
     */
    logout() {
      // Sign-out clears this browser only. An open shared cart stays open for everyone else.
      clearCustomerCartState(user?.email)
      localStorage.removeItem(STORAGE_KEY)
      setToken('')
      setUser(null)
      setError('')
    },
  }), [token, user, loading, error])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

/**
 * Reads the session from {@link AuthProvider}.
 *
 * @returns {{apiBase: string, token: string, user: ?object, loading: boolean, error: string, setError: Function, loginWithGoogleIdToken: Function, logout: Function}} the session
 * @throws {Error} when used outside AuthProvider
 */
export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider')
  }
  return ctx
}
