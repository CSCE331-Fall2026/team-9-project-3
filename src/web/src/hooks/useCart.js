/**
 * My cart for a signed-in customer. The cart is kept in sessionStorage per email, so a refresh
 * keeps it in this browser tab and a different customer on the same tab starts empty.
 * @module hooks/useCart
 */

import { useEffect, useState } from 'react'
import { savePickupOrder } from '../api/orders'
import {
  addItem,
  changeExtra,
  emptyTicket,
  removeEntree,
  removeMeal,
  removeSide,
  setActiveMeal,
  setMealEntree,
  setMealSide,
  setMealSize,
  toOrderPayload,
} from '../lib/ticket'

/**
 * sessionStorage key prefix; the customer's email follows it. Must match lib/sessionCleanup.js.
 */
const STORAGE_PREFIX = 'team9.customer.cart.v2.'

/**
 * Builds the storage key for one customer.
 *
 * @param {string} email customer email
 * @returns {string} the sessionStorage key
 */
function storageKey(email) {
  return `${STORAGE_PREFIX}${email}`
}

/**
 * Loads a saved cart, falling back to an empty one when there is no email, nothing saved,
 * the saved value is malformed, or storage is blocked.
 *
 * @param {string} [email] customer email
 * @returns {Ticket} the saved cart with no error, or an empty ticket
 */
function readTicket(email) {
  if (!email) {
    return emptyTicket()
  }
  try {
    const raw = sessionStorage.getItem(storageKey(email))
    const parsed = raw ? JSON.parse(raw) : null
    if (!parsed || !Array.isArray(parsed.meals) || !Array.isArray(parsed.extras)) {
      return emptyTicket()
    }
    return {
      meals: parsed.meals,
      extras: parsed.extras,
      activeMealId: parsed.activeMealId || null,
      error: '',
    }
  } catch {
    return emptyTicket()
  }
}

/**
 * Saves the cart's meals, extras, and active meal. If storage is blocked or full the cart
 * still works in memory.
 *
 * @param {string} [email] customer email; does nothing when empty
 * @param {Ticket} ticket cart to save
 * @returns {void}
 */
function writeTicket(email, ticket) {
  if (!email) {
    return
  }
  try {
    sessionStorage.setItem(storageKey(email), JSON.stringify({
      meals: ticket.meals,
      extras: ticket.extras,
      activeMealId: ticket.activeMealId,
    }))
  } catch {
    // Keep the cart usable in memory when browser storage is blocked or full.
  }
}

/**
 * Holds My cart and places it as a personal pickup order.
 *
 * @param {string} email signed-in customer's email; changing it loads that customer's cart
 * @param {string} token customer session token
 * @returns {object} `ticket`, `saving`, `savedOrder` (the last placed order, or null), `save()`,
 *   `clearCart()`, and the edit actions
 *   `addItem(item)`, `removeSide(mealId, index)`, `removeEntree(mealId, index)`,
 *   `removeMeal(mealId)`, `setActiveMeal(mealId)`, `setMealSize(mealId, size)`,
 *   `setMealSide(mealId, index, item)`, `setMealEntree(mealId, index, item)`, and
 *   `changeExtra(itemId, quantity)`, each a wrapper around the lib/ticket.js function of the same name
 */
export function useCart(email, token) {
  const [ticket, setTicket] = useState(() => readTicket(email))
  const [saving, setSaving] = useState(false)
  const [savedOrder, setSavedOrder] = useState(null)

  useEffect(() => {
    setTicket(readTicket(email))
    setSavedOrder(null)
  }, [email])

  /**
   * Applies a pure ticket change, saves the result, and hides the last order banner.
   *
   * @param {function(Ticket): Ticket} change function from lib/ticket.js
   * @returns {void}
   */
  function apply(change) {
    setSavedOrder(null)
    setTicket((current) => {
      const next = change(current)
      writeTicket(email, next)
      return next
    })
  }

  /**
   * Places the cart as a pickup order. Refuses (with `ticket.error`) when signed out, a meal is
   * unfinished, or the cart is empty. On success the cart is emptied and `savedOrder` is set.
   * Ignored while a save is already running.
   *
   * @returns {Promise<void>}
   */
  async function save() {
    if (saving) return
    if (!token) {
      setTicket((current) => ({
        ...current,
        error: 'Sign in again to place a pickup order.',
      }))
      return
    }

    let payload
    try {
      payload = toOrderPayload(ticket)
    } catch (err) {
      setTicket((current) => ({ ...current, error: String(err.message || err) }))
      return
    }

    setSaving(true)
    setTicket((current) => ({ ...current, error: '' }))
    try {
      const order = await savePickupOrder(payload, token)
      setSavedOrder(order)
      setTicket(emptyTicket())
      try {
        sessionStorage.removeItem(storageKey(email))
      } catch {
        // The order is already placed even if browser storage is unavailable.
      }
    } catch (err) {
      setTicket((current) => ({ ...current, error: String(err.message || err) }))
    } finally {
      setSaving(false)
    }
  }

  return {
    ticket,
    saving,
    savedOrder,
    save,
    addItem: (item) => apply((current) => addItem(current, item)),
    removeSide: (mealId, index) => apply((current) => removeSide(current, mealId, index)),
    removeEntree: (mealId, index) => apply((current) => removeEntree(current, mealId, index)),
    removeMeal: (mealId) => apply((current) => removeMeal(current, mealId)),
    setActiveMeal: (mealId) => apply((current) => setActiveMeal(current, mealId)),
    setMealSize: (mealId, size) => apply((current) => setMealSize(current, mealId, size)),
    setMealSide: (mealId, index, item) => apply((current) => setMealSide(current, mealId, index, item)),
    setMealEntree: (mealId, index, item) => apply((current) => setMealEntree(current, mealId, index, item)),
    changeExtra: (itemId, quantity) => apply((current) => changeExtra(current, itemId, quantity)),
    clearCart: () => apply(() => emptyTicket()),
  }
}
