/**
 * The shared cart a customer hosts.
 * @module hooks/useSharedCart
 */

import { useEffect, useState } from 'react'
import { closeMySharedCart, createSharedCart, fetchMySharedCart } from '../api/sharedCarts'

/**
 * Holds the shared cart this customer hosts. It is loaded from the server when the page opens,
 * so it is still there after a refresh.
 *
 * @param {string} token customer session token
 * @returns {{cart: ?object, loading: boolean, creating: boolean, closing: boolean, error: string, create: function(): Promise<void>, close: function(): Promise<void>}} the hosted cart state
 */
export function useSharedCart(token) {
  const [cart, setCart] = useState(null)
  const [loading, setLoading] = useState(true)
  const [creating, setCreating] = useState(false)
  const [closing, setClosing] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false

    /**
     * Finds the customer's open hosted cart, if any. Does nothing without a token.
     *
     * @returns {Promise<void>}
     */
    async function load() {
      if (!token) {
        setLoading(false)
        return
      }
      try {
        const found = await fetchMySharedCart(token)
        if (!cancelled) {
          setCart(found)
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
    // If the page closes mid-request, ignore the late answer.
    return () => {
      cancelled = true
    }
  }, [token])

  /**
   * Creates a fresh shared cart (the server closes any older open one) and shows its code.
   *
   * @returns {Promise<void>}
   */
  async function create() {
    setCreating(true)
    setError('')
    try {
      setCart(await createSharedCart(token))
    } catch (err) {
      setError(String(err.message || err))
    } finally {
      setCreating(false)
    }
  }

  /**
   * Host closes the cart for the group. Sign-out does not do this.
   *
   * @returns {Promise<void>}
   */
  async function close() {
    setClosing(true)
    setError('')
    try {
      await closeMySharedCart(token)
      setCart(null)
    } catch (err) {
      setError(String(err.message || err))
    } finally {
      setClosing(false)
    }
  }

  return { cart, loading, creating, closing, error, create, close }
}
