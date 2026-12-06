import { useCallback, useEffect, useState } from 'react'
import {
  addSharedCartItem,
  addSharedCartMeal,
  checkoutSharedCart,
  fetchSharedCart,
  joinSharedCart,
  removeSharedCartItem,
  removeSharedCartMeal,
} from '../api/sharedCarts'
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
    // Storage can be blocked. The cart still works until the page is refreshed.
  }
}

// The items in the shared cart this customer is working in.
// hostCode is the code of the cart they host (if any). A code they joined with wins over it.
// The cart lives on the server. The joined code is remembered in this browser so a refresh
// keeps you in the cart, and the items are re-fetched every few seconds so friends' items show up.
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

  const applyReply = useCallback((reply) => {
    setCart(reply.cart)
    setItems(reply.items || [])
    setMeals(reply.meals || [])
    setSubtotal(reply.subtotal || 0)
  }, [])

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

  // Runs one change (add or remove) and shows the cart the server sends back.
  // Returns true if it worked, so a form can reset itself.
  async function change(setBusy, request) {
    setBusy(true)
    setError('')
    try {
      applyReply(await request())
      return true
    } catch (err) {
      setError(String(err.message || err))
      return false
    } finally {
      setBusy(false)
    }
  }

  function addItem(menuItemId) {
    return change(setAdding, () => addSharedCartItem(code, menuItemId, token))
  }

  // meal is { sizeId, sideIds, entreeIds }.
  function addMeal(meal) {
    return change(setAdding, () => addSharedCartMeal(code, meal, token))
  }

  // Only lines you added can be removed. The server says so if it is someone else's.
  function removeMeal(mealId) {
    return change(setRemoving, () => removeSharedCartMeal(code, mealId, token))
  }

  function removeItem(itemId) {
    return change(setRemoving, () => removeSharedCartItem(code, itemId, token))
  }

  function placeOrder() {
    return change(setPlacing, () => checkoutSharedCart(code, token))
  }

  // Stop working in a joined cart. This does not delete the cart for the others.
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
    placeOrder,
    leave,
  }
}
