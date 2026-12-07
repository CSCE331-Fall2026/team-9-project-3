/**
 * Pure functions for building a cashier ticket or My cart: meals with a size, sides, and
 * entrees, plus extras. Every change returns a new ticket and never edits the old one, so React
 * state updates stay simple. A change that is not allowed returns the ticket with `error` set.
 *
 * @typedef {object} Ticket
 * @property {Array<Meal>} meals meals in the order
 * @property {Array<{item: object, quantity: number}>} extras items sold on their own
 * @property {?string} activeMealId meal that new sides and entrees go into
 * @property {string} error message to show for the last refused change, or ""
 *
 * @typedef {object} Meal
 * @property {string} id client-side id
 * @property {object} size the size item (Bowl, Plate, …)
 * @property {Array<object>} sides chosen sides
 * @property {Array<object>} entrees chosen entrees
 * @module lib/ticket
 */

/**
 * Sides and entrees each meal size holds. A full meal does not grow into extra entrees;
 * start another size instead. The same rules are checked again in OrderDao when an order is saved.
 */
const MEAL_SLOTS = {
  Bowl: { sides: 1, entrees: 1 },
  Plate: { sides: 1, entrees: 2 },
  'Bigger Plate': { sides: 1, entrees: 3 },
  'Kids Meal': { sides: 1, entrees: 1 },
  'A La Carte': { sides: 0, entrees: 1 },
}

/**
 * Creates a ticket with nothing in it.
 *
 * @returns {Ticket} no meals, no extras, no active meal, no error
 */
export function emptyTicket() {
  return { meals: [], extras: [], activeMealId: null, error: '' }
}

/**
 * Reports whether an item starts a meal.
 *
 * @param {object} item menu item
 * @returns {boolean} true for a Size item with known slots
 */
export function isMealSize(item) {
  return item?.category === 'Size' && Boolean(MEAL_SLOTS[item.name])
}

/**
 * Copies only the fields a ticket keeps from a menu item, with the price as a number.
 *
 * @param {object} item menu item
 * @returns {{id: number, name: string, basePrice: number, category: string}} the copy
 */
function snap(item) {
  return {
    id: item.id,
    name: item.name,
    basePrice: Number(item.basePrice),
    category: item.category,
  }
}

/**
 * Deep-copies a ticket and clears its error, so each change starts clean.
 *
 * @param {Ticket} ticket current ticket
 * @returns {Ticket} the copy
 */
function clone(ticket) {
  return {
    meals: ticket.meals.map((meal) => ({
      id: meal.id,
      size: { ...meal.size },
      sides: meal.sides.map((item) => ({ ...item })),
      entrees: meal.entrees.map((item) => ({ ...item })),
    })),
    extras: ticket.extras.map((line) => ({
      item: { ...line.item },
      quantity: line.quantity,
    })),
    activeMealId: ticket.activeMealId,
    error: '',
  }
}

/**
 * Finds the meal new sides and entrees go into.
 *
 * @param {Ticket} ticket current ticket
 * @returns {?Meal} the active meal, or null
 */
function activeMeal(ticket) {
  return ticket.meals.find((meal) => meal.id === ticket.activeMealId) || null
}

/**
 * Makes a client-side id for a new meal from the time and a random suffix.
 *
 * @returns {string} id such as "meal-lx2k9-4f8az"
 */
function newMealId() {
  return `meal-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`
}

/**
 * Looks up how many sides and entrees a size holds.
 *
 * @param {string} sizeName size name, such as "Plate"
 * @returns {?{sides: number, entrees: number}} the slots, or null for an unknown size
 */
export function slotsFor(sizeName) {
  return MEAL_SLOTS[sizeName] || null
}

/**
 * Reports whether a meal's side and entree counts exactly match its size.
 *
 * @param {Meal} meal meal to check
 * @returns {boolean} true when the meal can be saved
 */
export function mealComplete(meal) {
  const slots = slotsFor(meal.size.name)
  if (!slots) {
    return false
  }
  return meal.sides.length === slots.sides && meal.entrees.length === slots.entrees
}

/**
 * Works out a meal's price: the size price plus any premium entree upcharge. Included sides add nothing.
 *
 * @param {Meal} meal meal to price
 * @returns {number} price in dollars
 */
export function mealPrice(meal) {
  const premiums = meal.entrees.reduce((sum, item) => sum + Number(item.basePrice || 0), 0)
  return Number(meal.size.basePrice) + premiums
}

/**
 * Adds up every meal and extra line.
 *
 * @param {Ticket} ticket current ticket
 * @returns {number} subtotal before tax, in dollars
 */
export function ticketSubtotal(ticket) {
  const meals = ticket.meals.reduce((sum, meal) => sum + mealPrice(meal), 0)
  const extras = ticket.extras.reduce(
    (sum, line) => sum + Number(line.item.basePrice) * line.quantity,
    0,
  )
  return meals + extras
}

/**
 * Describes what a meal still needs, for the line under the meal title.
 *
 * @param {Meal} meal meal to describe
 * @returns {string} "Ready", "Needs 1 side and 2 entrees", or "Not a meal"
 */
export function mealStatus(meal) {
  const slots = slotsFor(meal.size.name)
  if (!slots) {
    return 'Not a meal'
  }
  const needSide = slots.sides - meal.sides.length
  const needEntree = slots.entrees - meal.entrees.length
  if (needSide <= 0 && needEntree <= 0) {
    return 'Ready'
  }
  const parts = []
  if (needSide > 0) {
    parts.push(`${needSide} side`)
  }
  if (needEntree > 0) {
    parts.push(`${needEntree} entree${needEntree === 1 ? '' : 's'}`)
  }
  return `Needs ${parts.join(' and ')}`
}

/**
 * Reports whether nothing has been added.
 *
 * @param {Ticket} ticket current ticket
 * @returns {boolean} true with no meals and no extras
 */
export function isEmptyTicket(ticket) {
  return ticket.meals.length === 0 && ticket.extras.length === 0
}

/**
 * Builds the message shown when a meal already has all its entrees.
 *
 * @param {Meal} meal the full meal
 * @param {{entrees: number}} slots that meal's slots
 * @returns {string} advice such as "A plate includes 2 entrees. Remove one, or start a Bigger Plate."
 */
function entreeFullMessage(meal, slots) {
  if (meal.size.name === 'Plate') {
    return 'A plate includes 2 entrees. Remove one, or start a Bigger Plate.'
  }
  if (meal.size.name === 'Bigger Plate') {
    return 'A bigger plate includes 3 entrees. Remove one, or start another meal.'
  }
  if (meal.size.name === 'A La Carte') {
    return 'A la carte is one entree. Remove it, or start a plate for a full meal.'
  }
  return `${meal.size.name} includes ${slots.entrees} entree. Remove it, or start a Plate.`
}

/**
 * Adds one of an item as an extra, raising the quantity if it is already there. Edits the
 * ticket it is given, so only call it on a clone.
 *
 * @param {Ticket} ticket cloned ticket
 * @param {object} item menu item
 * @returns {Ticket} the same ticket
 */
function addExtra(ticket, item) {
  const existing = ticket.extras.find((line) => line.item.id === item.id)
  if (existing) {
    existing.quantity += 1
    return ticket
  }
  ticket.extras.push({ item: snap(item), quantity: 1 })
  return ticket
}

/**
 * Adds a tapped menu item where it belongs. A size starts a new meal (or replaces the size of
 * an empty active meal). An entree or side fills the active meal. A side with no room, an
 * appetizer, or a drink becomes an extra.
 *
 * @param {Ticket} ticket current ticket
 * @param {object} item menu item that was tapped
 * @returns {Ticket} the new ticket; `error` is set when an entree has no meal or the meal is full
 */
export function addItem(ticket, item) {
  const next = clone(ticket)

  if (isMealSize(item)) {
    const current = activeMeal(next)
    if (current && current.sides.length === 0 && current.entrees.length === 0) {
      current.size = snap(item)
      return next
    }
    const meal = { id: newMealId(), size: snap(item), sides: [], entrees: [] }
    next.meals.push(meal)
    next.activeMealId = meal.id
    return next
  }

  if (item.category === 'Entree') {
    const meal = activeMeal(next)
    if (!meal) {
      next.error = 'Choose a size first.'
      return next
    }
    const slots = slotsFor(meal.size.name)
    if (meal.entrees.length >= slots.entrees) {
      next.error = entreeFullMessage(meal, slots)
      return next
    }
    meal.entrees.push(snap(item))
    return next
  }

  if (item.category === 'Side') {
    const meal = activeMeal(next)
    const slots = meal ? slotsFor(meal.size.name) : null
    if (meal && slots && meal.sides.length < slots.sides) {
      meal.sides.push(snap(item))
      return next
    }
    return addExtra(next, item)
  }

  if (item.category === 'Appetizer' || item.category === 'Drink') {
    return addExtra(next, item)
  }

  next.error = 'That item is not on the menu.'
  return next
}

/**
 * Removes one side from a meal.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to change
 * @param {number} index position of the side
 * @returns {Ticket} the new ticket
 */
export function removeSide(ticket, mealId, index) {
  const next = clone(ticket)
  const meal = next.meals.find((row) => row.id === mealId)
  if (meal) {
    meal.sides.splice(index, 1)
  }
  return next
}

/**
 * Removes one entree from a meal.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to change
 * @param {number} index position of the entree
 * @returns {Ticket} the new ticket
 */
export function removeEntree(ticket, mealId, index) {
  const next = clone(ticket)
  const meal = next.meals.find((row) => row.id === mealId)
  if (meal) {
    meal.entrees.splice(index, 1)
  }
  return next
}

/**
 * Removes a whole meal. If it was active, the last remaining meal becomes active.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to remove
 * @returns {Ticket} the new ticket
 */
export function removeMeal(ticket, mealId) {
  const next = clone(ticket)
  next.meals = next.meals.filter((meal) => meal.id !== mealId)
  if (next.activeMealId === mealId) {
    next.activeMealId = next.meals.length > 0 ? next.meals[next.meals.length - 1].id : null
  }
  return next
}

/**
 * Chooses which meal new sides and entrees go into.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to make active
 * @returns {Ticket} the new ticket
 */
export function setActiveMeal(ticket, mealId) {
  const next = clone(ticket)
  next.activeMealId = mealId
  return next
}

/**
 * Finds a meal by id.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to find
 * @returns {?Meal} the meal, or null
 */
function findMeal(ticket, mealId) {
  return ticket.meals.find((meal) => meal.id === mealId) || null
}

/**
 * Swaps the size of a meal already in the order. A smaller size is refused while the meal
 * still has too many sides or entrees.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to change
 * @param {object} sizeItem new size item
 * @returns {Ticket} the new ticket, with `error` set when the swap is refused
 */
export function setMealSize(ticket, mealId, sizeItem) {
  const next = clone(ticket)
  const meal = findMeal(next, mealId)
  if (!meal || !isMealSize(sizeItem)) {
    next.error = 'Pick a meal size.'
    return next
  }
  const slots = slotsFor(sizeItem.name)
  if (meal.sides.length > slots.sides) {
    const sideLabel = slots.sides === 0 ? 'no side' : `${slots.sides} side`
    next.error = `${sizeItem.name} includes ${sideLabel}. Remove a side first.`
    return next
  }
  if (meal.entrees.length > slots.entrees) {
    const entreeLabel = `${slots.entrees} entree${slots.entrees === 1 ? '' : 's'}`
    next.error = `${sizeItem.name} includes ${entreeLabel}. Remove one first.`
    return next
  }
  meal.size = snap(sizeItem)
  next.activeMealId = meal.id
  return next
}

/**
 * Sets, replaces, or clears one side or entree slot of a meal, used by the meal dropdowns.
 * Slots fill in order, so an empty earlier slot must be filled first.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to change
 * @param {number} index slot position
 * @param {?object} item item to put there, or null to clear the slot
 * @param {'side'|'entree'} kind which list to change
 * @returns {Ticket} the new ticket, with `error` set when the slot or item is not allowed
 */
function setMealPart(ticket, mealId, index, item, kind) {
  const next = clone(ticket)
  const meal = findMeal(next, mealId)
  const slots = meal ? slotsFor(meal.size.name) : null
  const list = meal ? meal[kind === 'side' ? 'sides' : 'entrees'] : null
  const limit = slots ? slots[kind === 'side' ? 'sides' : 'entrees'] : 0
  if (!meal || !list || index < 0 || index >= limit) {
    next.error = kind === 'side'
      ? 'That meal cannot take another side.'
      : 'That meal cannot take another entree.'
    return next
  }
  if (!item) {
    if (index < list.length) {
      list.splice(index, 1)
    }
    next.activeMealId = meal.id
    return next
  }
  if (item.category !== (kind === 'side' ? 'Side' : 'Entree')) {
    next.error = kind === 'side' ? 'Pick a side.' : 'Pick an entree.'
    return next
  }
  if (index < list.length) {
    list[index] = snap(item)
  } else if (index === list.length) {
    list.push(snap(item))
  } else {
    next.error = kind === 'side' ? 'Fill the earlier side first.' : 'Fill the earlier entree first.'
    return next
  }
  next.activeMealId = meal.id
  return next
}

/**
 * Sets or clears one side slot of a meal. See {@link setMealPart}.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to change
 * @param {number} index side slot
 * @param {?object} item side item, or null to clear
 * @returns {Ticket} the new ticket
 */
export function setMealSide(ticket, mealId, index, item) {
  return setMealPart(ticket, mealId, index, item, 'side')
}

/**
 * Sets or clears one entree slot of a meal. See {@link setMealPart}.
 *
 * @param {Ticket} ticket current ticket
 * @param {string} mealId meal to change
 * @param {number} index entree slot
 * @param {?object} item entree item, or null to clear
 * @returns {Ticket} the new ticket
 */
export function setMealEntree(ticket, mealId, index, item) {
  return setMealPart(ticket, mealId, index, item, 'entree')
}

/**
 * Sets the quantity of an extra. 0 or less removes it; more than 99 is refused.
 *
 * @param {Ticket} ticket current ticket
 * @param {number} itemId menu item id of the extra
 * @param {number|string} quantity new quantity from the input
 * @returns {Ticket} the new ticket; unchanged when the quantity is not a number
 */
export function changeExtra(ticket, itemId, quantity) {
  const next = clone(ticket)
  const qty = Number(quantity)
  if (!Number.isFinite(qty)) {
    return next
  }
  if (qty <= 0) {
    next.extras = next.extras.filter((line) => line.item.id !== itemId)
    return next
  }
  if (qty > 99) {
    next.error = 'Quantity cannot be more than 99.'
    return next
  }
  next.extras = next.extras.map((line) => (
    line.item.id === itemId ? { ...line, quantity: qty } : line
  ))
  return next
}

/**
 * Turns a finished ticket into the body the order routes expect.
 *
 * @param {Ticket} ticket current ticket
 * @returns {{meals: Array<{sizeId: number, sideIds: number[], entreeIds: number[]}>, items: Array<{menuItemId: number, quantity: number}>}} the request body
 * @throws {Error} when a meal is not complete or the ticket is empty
 */
export function toOrderPayload(ticket) {
  const open = ticket.meals.find((meal) => !mealComplete(meal))
  if (open) {
    throw new Error(`Finish the ${open.size.name} (${mealStatus(open).toLowerCase()}) or remove it.`)
  }
  if (isEmptyTicket(ticket)) {
    throw new Error('Add a meal or an item before saving.')
  }
  return {
    meals: ticket.meals.map((meal) => ({
      sizeId: meal.size.id,
      sideIds: meal.sides.map((item) => item.id),
      entreeIds: meal.entrees.map((item) => item.id),
    })),
    items: ticket.extras.map((line) => ({
      menuItemId: line.item.id,
      quantity: line.quantity,
    })),
  }
}
