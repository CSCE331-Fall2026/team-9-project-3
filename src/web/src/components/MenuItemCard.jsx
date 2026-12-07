/**
 * One menu item card. Customer cards lead with a picture; cashier cards stay compact.
 * @module components/MenuItemCard
 */

import { useEffect, useState } from 'react'
import { describeItem, formatPrice } from '../lib/menu'
import { menuImageFallback, menuImageSrc } from '../lib/menuImages'
import './menu.css'
import './order.css'

/**
 * Categories that can be added to the shared cart without a meal.
 */
const SHARED_ALONE = ['Side', 'Appetizer', 'Drink']

/**
 * Shows an item's name, category, nutrition line, price, and add buttons. The picture has an
 * empty `alt` on purpose: it is decorative because the item name is right next to it. If the
 * picture fails to load, a category placeholder is shown instead.
 *
 * @param {object} props
 * @param {object} props.item menu item
 * @param {'customer'|'cashier'} [props.variant='customer'] whether to show the picture
 * @param {function(object): void} [props.onAdd] adds the item to My cart or the ticket; no button without it
 * @param {boolean} [props.addDisabled=false] disables the add button
 * @param {function(object): void} [props.onAddShared] adds the item to the shared cart; only shown for sides, appetizers, and drinks
 * @param {boolean} [props.sharedDisabled=false] disables the shared cart button
 * @returns {JSX.Element} a list item
 */
function MenuItemCard({ item, variant = 'customer', onAdd, addDisabled = false, onAddShared, sharedDisabled = false }) {
  const detail = describeItem(item)
  const [src, setSrc] = useState(() => menuImageSrc(item))
  const showImage = variant === 'customer'

  useEffect(() => {
    setSrc(menuImageSrc(item))
  }, [item])

  /**
   * Swaps in the category placeholder once when the picture fails to load.
   *
   * @returns {void}
   */
  function handleImageError() {
    const fallback = menuImageFallback(item)
    if (src !== fallback) {
      setSrc(fallback)
    }
  }

  return (
    <li className={`menu-card menu-card--${variant}`}>
      {showImage ? (
        <div className="menu-card__media">
          <img
            className="menu-card__image"
            src={src}
            alt=""
            loading="lazy"
            onError={handleImageError}
          />
        </div>
      ) : null}

      <div className="menu-card__body">
        <span className="menu-card__name">{item.name}</span>
        <span className="menu-card__category">{item.category}</span>
        {detail ? <span className="menu-card__detail">{detail}</span> : null}
        <div className="menu-card__footer">
          <span className="menu-card__price">{formatPrice(item)}</span>
          {onAdd ? (
            <button
              type="button"
              className="add-button"
              onClick={() => onAdd(item)}
              disabled={addDisabled}
              aria-label={variant === 'cashier' ? `Add ${item.name} to the order` : `Add ${item.name} to My cart`}
            >
              {onAddShared ? 'Add to My cart' : 'Add'}
            </button>
          ) : null}
          {onAddShared && SHARED_ALONE.includes(item.category) ? (
            <button
              type="button"
              className="add-button secondary"
              onClick={() => onAddShared(item)}
              disabled={sharedDisabled}
              aria-label={`Add ${item.name} to Shared cart`}
            >
              Add to Shared cart
            </button>
          ) : null}
        </div>
      </div>
    </li>
  )
}

export default MenuItemCard
