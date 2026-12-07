/**
 * Loads the public menu.
 * @module api/menu
 */

import { apiGet } from './client'

/**
 * Loads every available menu item.
 *
 * @returns {Promise<Array<object>>} menu items with `id`, `name`, `category`, `basePrice`,
 *   nutrition fields, `allergens`, and `imageUrl`; an empty list if the reply is not a list
 * @throws {Error} when the request fails
 */
export async function fetchMenu() {
  const data = await apiGet('/api/menu')
  return Array.isArray(data) ? data : []
}
