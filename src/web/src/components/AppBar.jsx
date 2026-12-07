/**
 * Top bar shared by the employee screens: brand, section links, signed-in name, and sign-out.
 * @module components/AppBar
 */

import { NavLink } from 'react-router-dom'

/**
 * Section links shown on cashier screens.
 */
export const CASHIER_LINKS = [
  { to: '/cashier', label: 'Home', end: true },
  { to: '/cashier/menu', label: 'Menu', end: true },
  { to: '/cashier/tickets', label: 'Tickets', end: true },
]

/**
 * Section links shown on manager screens.
 */
export const MANAGER_LINKS = [
  { to: '/manager', label: 'Home', end: true },
  { to: '/manager/inventory', label: 'Inventory', end: true },
  { to: '/manager/sales', label: 'Sales', end: true },
]

/**
 * Renders the header. The current section link is marked active by the router (and gets
 * `aria-current="page"`). The brand is marked `notranslate` so Google Translate leaves it alone.
 *
 * @param {object} props
 * @param {Array<{to: string, label: string, end: (boolean|undefined)}>} [props.links=[]] section links; none hides the nav
 * @param {string} [props.name] signed-in person's name
 * @param {function(): void} [props.onSignOut] called by the Sign out button; no button without it
 * @param {boolean} [props.busy=false] disables Sign out while something is saving
 * @returns {JSX.Element} the header
 */
export default function AppBar({ links = [], name, onSignOut, busy = false }) {
  return (
    <header className="app-bar">
      <div className="app-bar__brand notranslate">
        <span className="app-bar__mark" aria-hidden="true" />
        <span className="app-bar__title">Panda Express</span>
        <span className="app-bar__product">POS</span>
      </div>
      {links.length > 0 ? (
        <nav className="app-bar__nav" aria-label="Sections">
          {links.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.end}
              className={({ isActive }) => (isActive ? 'app-bar__link is-active' : 'app-bar__link')}
            >
              {link.label}
            </NavLink>
          ))}
        </nav>
      ) : <span className="app-bar__nav" />}
      <div className="app-bar__account">
        {name ? <span className="app-bar__who">{name}</span> : null}
        {onSignOut ? (
          <button type="button" className="secondary" onClick={onSignOut} disabled={busy}>
            Sign out
          </button>
        ) : null}
      </div>
    </header>
  )
}
