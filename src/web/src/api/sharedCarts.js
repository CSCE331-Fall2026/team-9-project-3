import { apiGet, apiPost } from './client'

export async function createSharedCart(token) {
  const { cart } = await apiPost('/api/shared-carts', {}, token)
  return cart
}

export async function fetchMySharedCart(token) {
  const { cart } = await apiGet('/api/shared-carts/mine', token)
  return cart
}

export async function joinSharedCart(joinCode, token) {
  const { cart } = await apiPost('/api/shared-carts/join', { joinCode }, token)
  return cart
}

export async function fetchSharedCart(joinCode, token) {
  const { cart } = await apiGet(`/api/shared-carts/${encodeURIComponent(joinCode)}`, token)
  return cart
}

export async function updateSharedCart(joinCode, action, body, token) {
  const { cart } = await apiPost(`/api/shared-carts/${encodeURIComponent(joinCode)}/${action}`, body, token)
  return cart
}
