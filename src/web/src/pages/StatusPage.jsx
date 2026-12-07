/**
 * Public system status page at `/status`.
 * @module pages/StatusPage
 */

import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import AppBar, { CASHIER_LINKS, MANAGER_LINKS } from '../components/AppBar'
import { usePageTitle } from '../lib/usePageTitle'

/**
 * Shows whether the API and database are connected and lists the live menu. The free Render API
 * sleeps when idle and can take up to a minute to wake, so it shows "Checking…" until the health
 * check answers instead of "Not connected" right away. Signed-in employees also get their app bar
 * and a link back home.
 *
 * @returns {JSX.Element} the page
 */
export default function StatusPage() {
  const { apiBase, user, logout } = useAuth()
  usePageTitle('Status · Panda Express')
  const [health, setHealth] = useState({ status: 'loading' })
  const [menu, setMenu] = useState([])
  const [menuError, setMenuError] = useState('')

  useEffect(() => {
    let cancelled = false

    /**
     * Fetches `/api/health` and `/api/menu`, keeping each error separate.
     *
     * @returns {Promise<void>}
     */
    async function load() {
      try {
        const healthRes = await fetch(`${apiBase}/api/health`)
        const healthJson = await healthRes.json()
        if (!cancelled) {
          setHealth(healthJson)
        }
      } catch (err) {
        if (!cancelled) {
          setHealth({ status: 'error', message: String(err.message || err) })
        }
      }

      try {
        const menuRes = await fetch(`${apiBase}/api/menu`)
        if (!menuRes.ok) {
          throw new Error(`Menu request failed (${menuRes.status})`)
        }
        const menuJson = await menuRes.json()
        if (!cancelled) {
          setMenu(Array.isArray(menuJson) ? menuJson : [])
          setMenuError('')
        }
      } catch (err) {
        if (!cancelled) {
          setMenu([])
          setMenuError(String(err.message || err))
        }
      }
    }

    load()
    return () => {
      cancelled = true
    }
  }, [apiBase])

  // The free Render API sleeps when idle and can take up to a minute to wake up, so show
  // "Checking" until the health check answers instead of "Not connected" right away.
  const checking = health.status === 'loading'
  const apiOk = health.status === 'ok' && health.database === 'connected'
  const homePath = user?.role === 'customer' ? '/menu' : user?.role === 'manager' ? '/manager' : '/cashier'

  const links = user?.role === 'manager' ? MANAGER_LINKS : user?.role === 'cashier' ? CASHIER_LINKS : []

  return (
    <>
    {user ? <AppBar links={links} name={user.name} onSignOut={logout} /> : null}
    <main className="page">
      <header className="page-head">
        <p className="brand">Team 9 · Panda Express POS</p>
        <h1>System status</h1>
        <p className="lede">
          The web app, the Java API, and the Neon database.
        </p>
        {!user ? <Link className="text-link" to="/login">Employee sign in</Link> : (
          <p><Link className="text-link" to={homePath}>Back to {user.role} home</Link></p>
        )}
      </header>

      <section className="status" aria-live="polite">
        <h2>API status</h2>
        {checking ? (
          <>
            <p role="status"><span className="pill checking">Checking…</span></p>
            <p className="meta">The API may be waking up. This can take up to a minute.</p>
          </>
        ) : (
          <p>
            <span className={apiOk ? 'pill ok' : 'pill bad'}>
              {apiOk ? 'Connected' : 'Not connected'}
            </span>
          </p>
        )}
        <p className="meta">Endpoint: <code>{apiBase}/api/health</code></p>
        {health.message ? <p className="error" role="alert">{health.message}</p> : null}
      </section>

      <section className="menu">
        <h2>Live menu</h2>
        {menuError ? <p className="error" role="alert">{menuError}</p> : null}
        {!menuError && menu.length === 0 ? <p role="status">Loading menu…</p> : null}
        {menu.length > 0 ? (
          <ul className="menu-list">
            {menu.map((item) => (
              <li key={item.id}>
                <span className="name">{item.name}</span>
                <span className="category">{item.category}</span>
                <span className="price">${Number(item.basePrice).toFixed(2)}</span>
              </li>
            ))}
          </ul>
        ) : null}
      </section>
    </main>
    </>
  )
}
