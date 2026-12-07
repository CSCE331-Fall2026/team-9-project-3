/**
 * Shared cart routes. Every cart reply has the same shape:
 * `{ cart, items, meals, subtotal }`, where `items` are extras (appetizers, drinks, a side on its
 * own) with quantity and who added them, `meals` are
 * `{ id, sizeName, sideNames, entreeNames, price, addedByName, addedByEmail }`, and `subtotal` is
 * the running total before tax, worked out by the server.
 * @module api/sharedCarts
 */

import { apiDelete, apiGet, apiPatch, apiPost, apiPut } from './client'

/**
 * Creates a fresh shared cart. Any open cart this customer already hosts is closed first.
 *
 * @param {string} token customer session token
 * @returns {Promise<{id: number, joinCode: string, hostName: string, status: string, createdAt: string}>} the new cart
 * @throws {Error} when the request fails
 */
export async function createSharedCart(token) {
  const data = await apiPost('/api/shared-carts', {}, token)
  return data.cart
}

/**
 * Finds the customer's open hosted cart, so it comes back after a refresh.
 *
 * @param {string} token customer session token
 * @returns {Promise<object|null>} the cart, or null if they have not made one
 * @throws {Error} when the request fails
 */
export async function fetchMySharedCart(token) {
  const data = await apiGet('/api/shared-carts/mine', token)
  return data.cart || null
}

/**
 * Closes the host's open shared cart on purpose. Sign-out does not call this.
 *
 * @param {string} [token] customer session token; does nothing without one
 * @returns {Promise<void>}
 * @throws {Error} when the request fails
 */
export async function closeMySharedCart(token) {
  if (!token) {
    return
  }
  await apiPost('/api/shared-carts/close-mine', {}, token)
}

/**
 * Joins a shared cart with the code a friend gave you.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} with the API's message for a wrong or closed code
 */
export function joinSharedCart(joinCode, token) {
  return apiPost('/api/shared-carts/join', { joinCode }, token)
}

/**
 * Loads the cart's current contents, for refreshing and polling. Still works after the
 * host places the order, when the cart also has `orderId` and `orderSubtotal`.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} for a wrong or closed code
 */
export function fetchSharedCart(joinCode, token) {
  return apiGet(`/api/shared-carts/${encodeURIComponent(joinCode)}`, token)
}

/**
 * Adds one of a menu item to the cart (an appetizer, a drink, or a side on its own).
 * Adding the same item again raises its quantity.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {number} menuItemId item to add
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} with the API's message, for example for an entree outside a meal
 */
export function addSharedCartItem(joinCode, menuItemId, token) {
  return apiPost(`/api/shared-carts/${encodeURIComponent(joinCode)}/items`, { menuItemId }, token)
}

/**
 * Adds one meal to the cart.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {{sizeId: number, sideIds: number[], entreeIds: number[]}} meal the size, sides, and entrees
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} with the API's message if the meal breaks a rule, for example a third entree on a Plate
 */
export function addSharedCartMeal(joinCode, meal, token) {
  return apiPost(`/api/shared-carts/${encodeURIComponent(joinCode)}/meals`, meal, token)
}

/**
 * Removes a meal you added.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {number} mealId meal to remove
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} if it is gone or someone else added it
 */
export function removeSharedCartMeal(joinCode, mealId, token) {
  return apiDelete(`/api/shared-carts/${encodeURIComponent(joinCode)}/meals/${mealId}`, token)
}

/**
 * Removes an extra line you added.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {number} itemId line to remove
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} if it is gone or someone else added it
 */
export function removeSharedCartItem(joinCode, itemId, token) {
  return apiDelete(`/api/shared-carts/${encodeURIComponent(joinCode)}/items/${itemId}`, token)
}

/**
 * Sets the quantity on an extra line you added.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {number} itemId line to change
 * @param {number} quantity new quantity, 1 to 99
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} if the quantity is out of range or the line is not yours
 */
export function updateSharedCartItem(joinCode, itemId, quantity, token) {
  return apiPatch(
    `/api/shared-carts/${encodeURIComponent(joinCode)}/items/${itemId}`,
    { quantity },
    token,
  )
}

/**
 * Replaces a meal you added. Same body as adding one; a refused meal leaves the old one.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {number} mealId meal to replace
 * @param {{sizeId: number, sideIds: number[], entreeIds: number[]}} meal the new size, sides, and entrees
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the updated cart
 * @throws {Error} with the API's message if the meal breaks a rule or is not yours
 */
export function updateSharedCartMeal(joinCode, mealId, meal, token) {
  return apiPut(
    `/api/shared-carts/${encodeURIComponent(joinCode)}/meals/${mealId}`,
    meal,
    token,
  )
}

/**
 * Host places the open cart as one pickup order. Calling it again returns the same order.
 *
 * @param {string} joinCode the cart's 6 character code
 * @param {string} token customer session token
 * @returns {Promise<{cart: object, items: Array<object>, meals: Array<object>, subtotal: number}>} the cart, now with `orderId` and `orderSubtotal`
 * @throws {Error} if the caller is not the host or the cart is empty
 */
export function checkoutSharedCart(joinCode, token) {
  return apiPost(`/api/shared-carts/${encodeURIComponent(joinCode)}/checkout`, {}, token)
}

