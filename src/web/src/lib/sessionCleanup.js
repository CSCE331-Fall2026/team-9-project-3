/**
 * Browser leftovers for carts. Cleared on sign-out so the next person on this computer starts
 * with an empty cart. Storage errors are ignored so sign-out always finishes.
 * @module lib/sessionCleanup
 */

/**
 * sessionStorage key prefix for My cart; the customer's email follows it.
 */
const PERSONAL_CART_PREFIX = 'team9.customer.cart.v2.'
/**
 * localStorage key that remembers which shared cart this browser joined.
 */
const SHARED_JOIN_CODE_KEY = 'team9.pos.sharedCartCode'

/**
 * Removes the saved My cart for one customer.
 *
 * @param {string} [email] customer email; does nothing when empty
 * @returns {void}
 */
export function clearPersonalCart(email) {
  if (!email) {
    return
  }
  try {
    sessionStorage.removeItem(`${PERSONAL_CART_PREFIX}${email}`)
  } catch {
    // Storage can be blocked; sign-out still continues.
  }
}

/**
 * Forgets the shared cart code this browser joined.
 *
 * @returns {void}
 */
export function clearJoinedSharedCartCode() {
  try {
    localStorage.removeItem(SHARED_JOIN_CODE_KEY)
  } catch {
    // Storage can be blocked; sign-out still continues.
  }
}

/**
 * Clears both My cart and the joined shared cart code. Called on sign-out.
 *
 * @param {string} [email] customer email
 * @returns {void}
 */
export function clearCustomerCartState(email) {
  clearPersonalCart(email)
  clearJoinedSharedCartCode()
}
