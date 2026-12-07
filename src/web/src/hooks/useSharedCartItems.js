/**
 * The contents of the shared cart a customer is working in, whether they host it or joined it.
 * The cart lives on the server; this hook polls it every 5 seconds so friends' changes show up.
 * @module hooks/useSharedCartItems
 */

import { useCallback, useEffect, useState } from 'react'
import {
  addSharedCartItem,
  addSharedCartMeal,
  checkoutSharedCart,
  fetchSharedCart,
  joinSharedCart,
  removeSharedCartItem,
  removeSharedCartMeal,
  updateSharedCartItem,
  updateSharedCartMeal,
} from '../api/sharedCarts'
import { clearJoinedSharedCartCode } from '../lib/sessionCleanup'

/**
 * localStorage key for the code of a cart this browser joined.
 */
const STORAGE_KEY = 'team9.pos.sharedCartCode'
/**
 * How often the cart is re-fetched, in milliseconds.
 */
const POLL_MS = 5000

/**
 * Reads the joined cart code saved in this browser.
 *
 * @returns {string} the code, or "" when none is saved or storage is blocked
 */
function readSavedCode() {
  try {
    return localStorage.getItem(STORAGE_KEY) || ''
  } catch {
    return ''
  }
}

/**
 * Remembers or forgets the joined cart code. If storage is blocked the cart still works
 * until the page is refreshed.
 *
 * @param {string} code code to save, or "" to forget it
 * @returns {void}
 */
function saveCode(code) {
  try {
    if (code) {
      localStorage.setItem(STORAGE_KEY, code)
    } else {
      clearJoinedSharedCartCode()
    }
  } catch {
    // Storage can be blocked. The cart still works until the page is refreshed.
  }
}

/**
 * Loads and changes the shared cart. A code the customer joined with wins over the code of
 * the cart they host. The joined code is remembered in this browser so a refresh keeps you in the
 * cart. If the saved joined code stops matching an open cart, it is dropped.
 *
 * @param {string} token customer session token
 * @param {string} [hostCode] code of the cart this customer hosts, if any
 * @returns {object} `code`, `cart`, `items`, `meals`, `subtotal`, `joined` (true when using a joined
 *   code), the busy flags `joining`, `adding`, `removing`, `placing`, `error`, and the actions
 *   `join(code)`, `addItem(menuItemId)`, `addMeal(meal)`, `removeMeal(mealId)`, `removeItem(itemId)`,
 *   `setItemQuantity(itemId, quantity)`, `updateMeal(mealId, meal)`, `placeOrder()`, and `leave()`.
 *   With no code, the cart is null and the lists are empty.
 */
export function useSharedCartItems(token, hostCode) {
  const [joinedCode, setJoinedCode] = useState(readSavedCode)
  const [cart, setCart] = useState(null)
  const [items, setItems] = useState([])
  const [meals, setMeals] = useState([])
  const [subtotal, setSubtotal] = useState(0)
  const [joining, setJoining] = useState(false)
  const [adding, setAdding] = useState(false)
  const [removing, setRemoving] = useState(false)
  const [placing, setPlacing] = useState(false)
  const [error, setError] = useState('')

  const code = joinedCode || hostCode || ''

  /**
   * Stores a cart reply from the server.
   *
   * @param {{cart: object, items: (Array<object>|undefined), meals: (Array<object>|undefined), subtotal: (number|undefined)}} reply cart reply
   * @returns {void}
   */
  const applyReply = useCallback((reply) => {
    setCart(reply.cart)
    setItems(reply.items || [])
    setMeals(reply.meals || [])
    setSubtotal(reply.subtotal || 0)
  }, [])

  /**
   * Forgets the loaded cart contents in this browser.
   *
   * @returns {void}
   */
  const clearCart = useCallback(() => {
    setCart(null)
    setItems([])
    setMeals([])
    setSubtotal(0)
  }, [])

  // Load the cart now and every few seconds. Late answers from an old code are ignored.
  useEffect(() => {
    if (!token || !code) {
      return undefined
    }

    let cancelled = false

    /**
     * Fetches the cart once. Drops a stale joined code when the server says it no longer matches.
     *
     * @returns {Promise<void>}
     */
    async function refresh() {
      try {
        const reply = await fetchSharedCart(code, token)
        if (!cancelled) {
          applyReply(reply)
          setError('')
        }
      } catch (err) {
        if (!cancelled) {
          const message = String(err.message || err)
          setError(message)
          // Drop a stale saved join code so sign-in / hosting can recover.
          if (joinedCode && /did not match an open shared cart/i.test(message)) {
            saveCode('')
            setJoinedCode('')
            clearCart()
          }
        }
      }
    }

    refresh()
    const timer = setInterval(refresh, POLL_MS)
    return () => {
      cancelled = true
      clearInterval(timer)
    }
  }, [token, code, applyReply, clearCart])

  /**
   * Joins a friend's cart and remembers its code.
   *
   * @param {string} enteredCode code typed by the customer; spaces are trimmed
   * @returns {Promise<boolean>} true if the join worked; false with `error` set otherwise
   */
  async function join(enteredCode) {
    const trimmed = String(enteredCode || '').trim()
    if (!trimmed) {
      setError('Enter the code your friend gave you.')
      return false
    }
    setJoining(true)
    setError('')
    try {
      const reply = await joinSharedCart(trimmed, token)
      saveCode(reply.cart.joinCode)
      setJoinedCode(reply.cart.joinCode)
      applyReply(reply)
      return true
    } catch (err) {
      setError(String(err.message || err))
      return false
    } finally {
      setJoining(false)
    }
  }

  /**
   * Runs one change (add, edit, remove, or place) and shows the cart the server sends back.
   *
   * @param {function(boolean): void} setBusy busy flag to set while the request runs
   * @param {function(): Promise<object>} request API call that returns a cart reply
   * @returns {Promise<boolean>} true if it worked, so a form can reset itself
   */
  async function change(setBusy, request) {
    setBusy(true)
    setError('')
    try {
      applyReply(await request())
      // A poll that failed while this request ran must not leave a stale error on screen.
      setError('')
      return true
    } catch (err) {
      setError(String(err.message || err))
      return false
    } finally {
      setBusy(false)
    }
  }

  /**
   * Adds one of a side, appetizer, or drink.
   *
   * @param {number} menuItemId item to add
   * @returns {Promise<boolean>} true if it worked
   */
  function addItem(menuItemId) {
    return change(setAdding, () => addSharedCartItem(code, menuItemId, token))
  }

  /**
   * Adds one meal.
   *
   * @param {{sizeId: number, sideIds: number[], entreeIds: number[]}} meal size, sides, and entrees
   * @returns {Promise<boolean>} true if it worked
   */
  function addMeal(meal) {
    return change(setAdding, () => addSharedCartMeal(code, meal, token))
  }

  /**
   * Removes a meal you added. The server refuses if it is someone else's.
   *
   * @param {number} mealId meal to remove
   * @returns {Promise<boolean>} true if it worked
   */
  function removeMeal(mealId) {
    return change(setRemoving, () => removeSharedCartMeal(code, mealId, token))
  }

  /**
   * Removes an extra line you added. The server refuses if it is someone else's.
   *
   * @param {number} itemId line to remove
   * @returns {Promise<boolean>} true if it worked
   */
  function removeItem(itemId) {
    return change(setRemoving, () => removeSharedCartItem(code, itemId, token))
  }

  /**
   * Changes the quantity of an extra line you added.
   *
   * @param {number} itemId line to change
   * @param {number} quantity 1 to 99
   * @returns {Promise<boolean>} true if it worked
   */
  function setItemQuantity(itemId, quantity) {
    return change(setRemoving, () => updateSharedCartItem(code, itemId, quantity, token))
  }

  /**
   * Replaces a meal you added.
   *
   * @param {number} mealId meal to replace
   * @param {{sizeId: number, sideIds: number[], entreeIds: number[]}} meal new size, sides, and entrees
   * @returns {Promise<boolean>} true if it worked
   */
  function updateMeal(mealId, meal) {
    return change(setRemoving, () => updateSharedCartMeal(code, mealId, meal, token))
  }

  /**
   * Host places the cart as one pickup order.
   *
   * @returns {Promise<boolean>} true if it worked
   */
  function placeOrder() {
    return change(setPlacing, () => checkoutSharedCart(code, token))
  }

  /**
   * Stops working in a joined cart. This does not delete the cart for the others.
   *
   * @returns {void}
   */
  function leave() {
    saveCode('')
    setJoinedCode('')
    clearCart()
    setError('')
  }

  // With no code there is no cart, whatever was loaded before.
  return {
    code,
    cart: code ? cart : null,
    items: code ? items : [],
    meals: code ? meals : [],
    subtotal: code ? subtotal : 0,
    joined: Boolean(joinedCode),
    joining,
    adding,
    removing,
    placing,
    error,
    join,
    addItem,
    addMeal,
    removeMeal,
    removeItem,
    setItemQuantity,
    updateMeal,
    placeOrder,
    leave,
  }
}
