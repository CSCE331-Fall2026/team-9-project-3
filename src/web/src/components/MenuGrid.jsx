/**
 * Category tabs plus the list of menu cards.
 * @module components/MenuGrid
 */

import { useState } from 'react'
import { getCategories, visibleItems } from '../lib/menu'
import CategoryTabs, { ALL } from './CategoryTabs'
import MenuItemCard from './MenuItemCard'
import './menu.css'

/**
 * Shows the menu filtered by the selected category. Owns which tab is selected; it starts on
 * "Size" when sizes exist (so a meal starts with a size), otherwise "All". Hidden categories never show.
 *
 * @param {object} props
 * @param {Array<object>} props.items menu items from the API
 * @param {'customer'|'cashier'} [props.variant='customer'] customer cards show pictures; cashier cards stay compact
 * @param {function(object): void} [props.onAdd] adds an item to My cart or the cashier ticket
 * @param {boolean} [props.addDisabled=false] disables the add buttons
 * @param {function(object): void} [props.onAddShared] adds an item to the shared cart
 * @param {boolean} [props.sharedDisabled=false] disables the shared cart buttons
 * @returns {JSX.Element} the tabs and the card list
 */
function MenuGrid({ items, variant = 'customer', onAdd, addDisabled = false, onAddShared, sharedDisabled = false }) {
  const [active, setActive] = useState(null)

  const shown = visibleItems(items)
  const categories = getCategories(shown)
  const preferred = active || (categories.includes('Size') ? 'Size' : ALL)
  const selected = preferred === ALL || categories.includes(preferred) ? preferred : ALL
  const filtered = selected === ALL ? shown : shown.filter((item) => item.category === selected)

  return (
    <div>
      <CategoryTabs categories={categories} active={selected} onChange={setActive} />
      <ul className={`menu-grid menu-grid--${variant}`}>
        {filtered.map((item) => (
          <MenuItemCard
            key={item.id}
            item={item}
            variant={variant}
            onAdd={onAdd}
            addDisabled={addDisabled}
            onAddShared={onAddShared}
            sharedDisabled={sharedDisabled}
          />
        ))}
      </ul>
    </div>
  )
}

export default MenuGrid
