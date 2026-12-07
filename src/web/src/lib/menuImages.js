/**
 * Picks the picture for a menu card. Prefers the URL stored in the database (`imageUrl`),
 * then the local photo named by item id, then a category placeholder drawing.
 * @module lib/menuImages
 */

/**
 * Placeholder drawing for each category, used when no photo loads.
 */
const CATEGORY_PLACEHOLDER = {
  Size: '/menu/placeholders/size.svg',
  Entree: '/menu/placeholders/entree.svg',
  Side: '/menu/placeholders/side.svg',
  Appetizer: '/menu/placeholders/appetizer.svg',
  Drink: '/menu/placeholders/drink.svg',
}

/**
 * Placeholder for an unknown category.
 */
const DEFAULT_PLACEHOLDER = '/menu/placeholders/default.svg'

/**
 * Chooses the first picture to try for an item.
 *
 * @param {{id: (number|undefined), category: (string|undefined), imageUrl: (string|undefined)}} item menu item
 * @returns {string} `imageUrl` when set, else `/menu/items/{id}.jpg`, else a placeholder path
 */
export function menuImageSrc(item) {
  if (item?.imageUrl) {
    return item.imageUrl
  }
  if (item?.id) {
    return `/menu/items/${item.id}.jpg`
  }
  return CATEGORY_PLACEHOLDER[item?.category] || DEFAULT_PLACEHOLDER
}

/**
 * Chooses the picture to swap in when the first one fails to load.
 *
 * @param {{category: (string|undefined)}} item menu item
 * @returns {string} the category placeholder path, or the default placeholder
 */
export function menuImageFallback(item) {
  return CATEGORY_PLACEHOLDER[item?.category] || DEFAULT_PLACEHOLDER
}
