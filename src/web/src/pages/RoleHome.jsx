import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { usePageTitle } from '../lib/usePageTitle'

export default function RoleHome({ role }) {
  const { apiBase, token, user, logout } = useAuth()
  usePageTitle(role === 'manager' ? 'Manager · Panda Express' : 'Cashier · Panda Express')
  const [message, setMessage] = useState('Loading…')
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false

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

  return (
    <main className="page">
      <header className="header">
        <p className="brand">Team 9 · Panda Express POS</p>
        <h1>{role === 'manager' ? 'Manager' : 'Cashier'} interface</h1>
        <p className="lede">
          Signed in as <strong>{user?.name}</strong> ({user?.email}) · role: <strong>{user?.role}</strong>
        </p>
      </header>

      <section className="status">
        {message ? <p role="status">{message}</p> : null}
        {error ? <p className="error" role="alert">{error}</p> : null}
        <div className="actions">
          {role === 'cashier' ? <Link className="text-link" to="/cashier/menu">View menu</Link> : null}
          {role === 'cashier' ? <Link className="text-link" to="/cashier/tickets">Pickup tickets</Link> : null}
          {role === 'manager' ? <Link className="text-link" to="/manager/inventory">View inventory</Link> : null}
          {role === 'manager' ? <Link className="text-link" to="/manager/sales">Sales summary</Link> : null}
          <Link className="text-link" to="/status">Deploy status</Link>
          <button type="button" className="secondary" onClick={logout}>Sign out</button>
        </div>
      </section>
    </main>
  )
}
