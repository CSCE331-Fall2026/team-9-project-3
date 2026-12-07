/**
 * Small fetch wrapper used by every API module. Each helper calls the Team 9 API at
 * {@link API_BASE}, parses the JSON reply, and throws an `Error` whose message is the API's own
 * `error` string (or "Request to … failed (status)") when the reply is not 2xx.
 * @module api/client
 */

/**
 * Base URL of the API from `VITE_API_URL`, without a trailing slash. Defaults to `http://localhost:8080` for laptop work.
 */
export const API_BASE = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '')

/**
 * Sends a GET request.
 *
 * @param {string} path API path starting with `/api/`
 * @param {string} [token] session token; pass it for routes that need a signed-in user
 * @returns {Promise<any>} the parsed JSON reply
 * @throws {Error} with the API's error message when the status is not 2xx
 */
export async function apiGet(path, token) {
  const headers = token ? { Authorization: `Bearer ${token}` } : {}
  const res = await fetch(`${API_BASE}${path}`, { headers })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    throw new Error(data.error || `Request to ${path} failed (${res.status})`)
  }
  return data
}

/**
 * Sends a DELETE request with the signed-in user's token.
 *
 * @param {string} path API path
 * @param {string} token session token
 * @returns {Promise<any>} the parsed JSON reply (the updated cart for shared cart routes)
 * @throws {Error} with the API's error message when the status is not 2xx
 */
export async function apiDelete(path, token) {
  const res = await fetch(`${API_BASE}${path}`, {
    method: 'DELETE',
    headers: { Authorization: `Bearer ${token}` },
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    throw new Error(data.error || `Request to ${path} failed (${res.status})`)
  }
  return data
}

/**
 * Sends a JSON POST with the signed-in user's token.
 *
 * @param {string} path API path
 * @param {object} body value to send as JSON
 * @param {string} token session token
 * @returns {Promise<any>} the parsed JSON reply
 * @throws {Error} with the API's error message when the status is not 2xx
 */
export function apiPost(path, body, token) {
  return apiWrite('POST', path, body, token)
}

/**
 * Sends a JSON PATCH with the signed-in user's token. Used to change a shared cart quantity.
 *
 * @param {string} path API path
 * @param {object} body value to send as JSON
 * @param {string} token session token
 * @returns {Promise<any>} the parsed JSON reply
 * @throws {Error} with the API's error message when the status is not 2xx
 */
export function apiPatch(path, body, token) {
  return apiWrite('PATCH', path, body, token)
}

/**
 * Sends a JSON PUT with the signed-in user's token. Used to replace a shared cart meal.
 *
 * @param {string} path API path
 * @param {object} body value to send as JSON
 * @param {string} token session token
 * @returns {Promise<any>} the parsed JSON reply
 * @throws {Error} with the API's error message when the status is not 2xx
 */
export function apiPut(path, body, token) {
  return apiWrite('PUT', path, body, token)
}

/**
 * Shared body of the write helpers: sends JSON with a bearer token and parses the reply.
 * A reply with no JSON body (such as 204) becomes an empty object.
 *
 * @param {string} method HTTP method
 * @param {string} path API path
 * @param {object} body value to send as JSON
 * @param {string} token session token
 * @returns {Promise<any>} the parsed JSON reply
 * @throws {Error} with the API's error message when the status is not 2xx
 */
async function apiWrite(method, path, body, token) {
  const res = await fetch(`${API_BASE}${path}`, {
    method,
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify(body),
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    throw new Error(data.error || `Request to ${path} failed (${res.status})`)
  }
  return data
}
