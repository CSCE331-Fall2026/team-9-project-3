/**
 * Category filter buttons above the menu grid.
 * @module components/CategoryTabs
 */

import './menu.css'

/**
 * Label of the tab that shows every category.
 */
const ALL = 'All'

/**
 * Renders one toggle button per category plus "All". The selected one has `aria-pressed="true"`.
 *
 * @param {object} props
 * @param {string[]} props.categories categories in tab order
 * @param {string} props.active selected category, or "All"
 * @param {function(string): void} props.onChange called with the category that was clicked
 * @returns {JSX.Element} the button row
 */
function CategoryTabs({ categories, active, onChange }) {
  return (
    <div className="category-tabs" role="group" aria-label="Menu categories">
      {[ALL, ...categories].map((category) => (
        <button
          key={category}
          type="button"
          aria-pressed={active === category}
          className={active === category ? 'category-tab active' : 'category-tab'}
          onClick={() => onChange(category)}
        >
          {category}
        </button>
      ))}
    </div>
  )
}

export { ALL }
export default CategoryTabs
