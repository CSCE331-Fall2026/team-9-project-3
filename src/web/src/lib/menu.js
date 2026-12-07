/**
 * Pure helpers for showing menu items: prices, detail lines, and category order.
 * @module lib/menu
 */

/**
 * Categories never shown. Seed data has a placeholder row in category "Category" (the Appetizer header) that is not a real item.
 */
const HIDDEN_CATEGORIES = ['Category']

/**
 * Formats an item's price for a menu card. Standard entrees are included with a meal, and a
 * higher entree price is shown as the upcharge.
 *
 * @param {{category: string, basePrice: (number|string)}} item menu item
 * @returns {string} "Included" for a $0 entree, "+$1.50" for a premium entree, otherwise "$8.30"
 */
export function formatPrice(item) {
  const price = Number(item.basePrice)
  if (item.category === 'Entree' && price === 0) {
    return 'Included'
  }
  if (item.category === 'Entree' && price > 0) {
    return `+$${price.toFixed(2)}`
  }
  return `$${price.toFixed(2)}`
}

/**
 * Builds a short detail line such as "520 cal · 25g protein · Contains: soy". Size and drink
 * rows are seeded with 0 calories, so 0 is treated as no nutrition info.
 *
 * @param {{calorie: (number|undefined), protein: (number|undefined), allergens: (string|undefined)}} item menu item
 * @returns {string} the detail line, or an empty string when there is nothing to show
 */
export function describeItem(item) {
  const parts = []
  if (item.calorie) {
    parts.push(`${item.calorie} cal`)
    if (item.protein) {
      parts.push(`${item.protein}g protein`)
    }
  }
  const allergens = (item.allergens || '')
    .split(',')
    .map((a) => a.trim())
    .filter(Boolean)
  if (allergens.length > 0) {
    parts.push(`Contains: ${allergens.join(', ')}`)
  }
  return parts.join(' · ')
}

/**
 * Drops hidden categories so they never reach the UI.
 *
 * @param {Array<{category: string}>} items menu items from the API
 * @returns {Array<object>} the items a person should see
 */
export function visibleItems(items) {
  return items.filter((item) => !HIDDEN_CATEGORIES.includes(item.category))
}

/**
 * Order of the category tabs: sizes first, then what goes in the meal, then add-ons.
 */
const CATEGORY_ORDER = ['Size', 'Entree', 'Side', 'Appetizer', 'Drink']

/**
 * Lists the categories present in the menu in tab order. Known categories follow
 * {@link CATEGORY_ORDER}; any new category is added at the end.
 *
 * @param {Array<{category: string}>} items menu items
 * @returns {string[]} category names
 */
export function getCategories(items) {
  const present = new Set(items.map((item) => item.category))
  const ordered = CATEGORY_ORDER.filter((category) => present.has(category))
  for (const category of present) {
    if (!ordered.includes(category)) {
      ordered.push(category)
    }
  }
  return ordered
}
