/**
 * Cashier home (`/cashier`) and manager home (`/manager`).
 * @module pages/RoleHome
 */

import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import AppBar, { CASHIER_LINKS, MANAGER_LINKS } from '../components/AppBar'
import { usePageTitle } from '../lib/usePageTitle'

/**
 * Confirms the role with the API, then shows a welcome and links to that role's tasks
 * (new order and pickup tickets for a cashier; inventory and sales for a manager) plus system status.
 *
 * @param {{role: ('cashier'|'manager')}} props which home to show
 * @returns {JSX.Element} the page
 */
export default function RoleHome({ role }) {
  const { apiBase, token, user, logout } = useAuth()
  usePageTitle(role === 'manager' ? 'Manager · Panda Express' : 'Cashier · Panda Express')
  const [message, setMessage] = useState('Loading…')
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false

    /**
     * Calls `/api/{role}/home` and shows its welcome message, or the error (such as a 403).
     *
     * @returns {Promise<void>}
     */
    async function load() {
      try {
        const res = await fetch(`${apiBase}/api/${role}/home`, {
          headers: { Authorization: `Bearer ${token}` },
        })
        const body = await res.json().catch(() => ({}))
        if (!res.ok) {
          throw new Error(body.error || `Could not open ${role} home`)
        }
        if (!cancelled) {
          setMessage(body.message || `Welcome, ${user?.name}`)
          setError('')
        }
      } catch (err) {
        if (!cancelled) {
          setError(String(err.message || err))
          setMessage('')
        }
      }
    }

    load()
    return () => {
      cancelled = true
    }
  }, [apiBase, role, token, user])

  const manager = role === 'manager'

  return (
    <>
    <AppBar
      links={manager ? MANAGER_LINKS : CASHIER_LINKS}
      name={user?.name}
      onSignOut={logout}
    />
    <main className="page">
      <header className="page-head">
        <h1>{manager ? 'Manager' : 'Cashier'}</h1>
        <p className="lede">
          Signed in as <strong>{user?.name}</strong> ({user?.email}).
        </p>
      </header>

      <section>
        {message ? <p role="status">{message}</p> : null}
        {error ? <p className="error" role="alert">{error}</p> : null}
        <nav className="home-grid" aria-label={manager ? 'Manager tasks' : 'Cashier tasks'}>
          {manager ? (
            <Link className="home-card" to="/manager/inventory">
              <strong>Inventory</strong>
              <span>Stock on hand, storage location, and what needs a reorder.</span>
            </Link>
          ) : (
            <Link className="home-card" to="/cashier/menu">
              <strong>New order</strong>
              <span>Ring up a meal. Saving it updates order history and inventory.</span>
            </Link>
          )}
          {manager ? (
            <Link className="home-card" to="/manager/sales">
              <strong>Sales report</strong>
              <span>Orders and sales for a time window, and a file you can download.</span>
            </Link>
          ) : (
            <Link className="home-card" to="/cashier/tickets">
              <strong>Pickup tickets</strong>
              <span>Personal pickup orders and one ticket for each group order.</span>
            </Link>
          )}
          <Link className="home-card" to="/status">
            <strong>System status</strong>
            <span>Whether the API and the live menu are connected.</span>
          </Link>
        </nav>
      </section>
    </main>
    </>
  )
}
