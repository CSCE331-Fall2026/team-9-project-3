import { apiDelete, apiGet, apiPost } from './client'

// Creates a fresh shared cart (closes any open one this customer already hosts).
// Returns the cart: { id, joinCode, hostName, status, createdAt }.
export async function createSharedCart(token) {
  const data = await apiPost('/api/shared-carts', {}, token)
  return data.cart
}

// The customer's open shared cart, or null if they have not made one.
export async function fetchMySharedCart(token) {
  const data = await apiGet('/api/shared-carts/mine', token)
  return data.cart || null
}

// Host closes the shared cart on purpose. Sign-out does not call this.
export async function closeMySharedCart(token) {
  if (!token) {
    return
  }
  await apiPost('/api/shared-carts/close-mine', {}, token)
}

// Every cart reply below has the same shape:
// { cart, items, meals, subtotal }
//   items: extras (apps, drinks, a side on its own), each with quantity and who added it
//   meals: { id, sizeName, sideNames, entreeNames, price, addedByName, addedByEmail }
//   subtotal: the running total before tax, worked out by the server

// Joins a shared cart with the code a friend gave you.
// Throws the API's message for a wrong or closed code.
export function joinSharedCart(joinCode, token) {
  return apiPost('/api/shared-carts/join', { joinCode }, token)
}

// The cart's current contents, for refreshing.
export function fetchSharedCart(joinCode, token) {
  return apiGet(`/api/shared-carts/${encodeURIComponent(joinCode)}`, token)
}

// Adds one of a menu item to the cart (an app, a drink, or a side on its own).
export function addSharedCartItem(joinCode, menuItemId, token) {
  return apiPost(`/api/shared-carts/${encodeURIComponent(joinCode)}/items`, { menuItemId }, token)
}

// Adds one meal: { sizeId, sideIds, entreeIds }. Throws the API's message if the meal breaks
// a rule, for example a third entree on a Plate.
export function addSharedCartMeal(joinCode, meal, token) {
  return apiPost(`/api/shared-carts/${encodeURIComponent(joinCode)}/meals`, meal, token)
}

// Removes a meal you added. Throws if it is gone or someone else added it.
export function removeSharedCartMeal(joinCode, mealId, token) {
  return apiDelete(`/api/shared-carts/${encodeURIComponent(joinCode)}/meals/${mealId}`, token)
}

// Removes an extra line you added. Throws if it is gone or someone else added it.
export function removeSharedCartItem(joinCode, itemId, token) {
  return apiDelete(`/api/shared-carts/${encodeURIComponent(joinCode)}/items/${itemId}`, token)
}

// Host places the open cart as one pickup order. Same cart reply, now with orderId.
export function checkoutSharedCart(joinCode, token) {
  return apiPost(`/api/shared-carts/${encodeURIComponent(joinCode)}/checkout`, {}, token)
}

