/**
 * The cashier's in-progress order.
 * @module hooks/useOrder
 */

import { useState } from 'react'
import { saveOrder } from '../api/orders'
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
 * Holds the cashier's ticket and saves it. Meals are priced by the API when they are saved.
 * The ticket is not stored, so a refresh starts a new order.
 *
 * @param {string} token cashier session token
 * @returns {object} `ticket`, `saving`, `savedOrder` (the last saved order, or null), `save()`,
 *   `clear()`, and the edit actions
 *   `addItem(item)`, `removeSide(mealId, index)`, `removeEntree(mealId, index)`,
 *   `removeMeal(mealId)`, `setActiveMeal(mealId)`, `setMealSize(mealId, size)`,
 *   `setMealSide(mealId, index, item)`, `setMealEntree(mealId, index, item)`, and
 *   `changeExtra(itemId, quantity)`, each a wrapper around the lib/ticket.js function of the same name
 */
export function useOrder(token) {
  const [ticket, setTicket] = useState(emptyTicket)
  const [saving, setSaving] = useState(false)
  const [savedOrder, setSavedOrder] = useState(null)

  /**
   * Applies a pure ticket change and hides the last saved order banner.
   *
   * @param {function(Ticket): Ticket} change function from lib/ticket.js
   * @returns {void}
   */
  function apply(change) {
    setSavedOrder(null)
    setTicket((current) => change(current))
  }

  /**
   * Saves the ticket as an in-store order. Refuses (with `ticket.error`) when a meal is
   * unfinished or the ticket is empty. On success the ticket is cleared and `savedOrder` is set.
   *
   * @returns {Promise<void>}
   */
  async function save() {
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
      const result = await saveOrder(payload, token)
      setSavedOrder(result)
      setTicket(emptyTicket())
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
    clear: () => apply(() => emptyTicket()),
  }
}
