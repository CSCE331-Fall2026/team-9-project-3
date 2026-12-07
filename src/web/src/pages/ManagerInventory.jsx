/**
 * Manager inventory screen at `/manager/inventory`.
 * @module pages/ManagerInventory
 */

import { useEffect, useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import AppBar, { MANAGER_LINKS } from '../components/AppBar'
import { usePageTitle } from '../lib/usePageTitle'
import '../components/menu.css'

/**
 * Storage location filters; "All" shows every row.
 */
const LOCATIONS = ['All', 'Pantry', 'Freezer', 'Refrigerator']

/**
 * Loads inventory from the API (never cached) and shows it as a table with a stock status for
 * each row: "Reorder" when quantity on hand is at or below the reorder level. The location buttons
 * filter the table, and a status line says how many rows are shown. Refresh loads again; a request
 * that is replaced or the page closing aborts the old one.
 *
 * @returns {JSX.Element} the page
 */
export default function ManagerInventory() {
  const { apiBase, token, user, logout } = useAuth()
  usePageTitle('Inventory · Panda Express')
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [refresh, setRefresh] = useState(0)
  const [location, setLocation] = useState('All')

  useEffect(() => {
    const controller = new AbortController()
    /**
     * Fetches the inventory and stores the rows or the error.
     *
     * @returns {Promise<void>}
     */
    async function load() {
      setLoading(true)
      setError('')
      setItems([])
      try {
        const res = await fetch(`${apiBase}/api/manager/inventory`, {
          headers: { Authorization: `Bearer ${token}` },
          cache: 'no-store',
          signal: controller.signal,
        })
        const body = await res.json()
        if (!res.ok) throw new Error(body.error || 'Could not load inventory.')
        if (!controller.signal.aborted) setItems(body)
      } catch (err) {
        if (!controller.signal.aborted) setError(err.message || 'Could not load inventory.')
      } finally {
        if (!controller.signal.aborted) setLoading(false)
      }
    }
    load()
    return () => controller.abort()
  }, [apiBase, token, refresh])

  const visible = location === 'All'
    ? items
    : items.filter((item) => item.storageLocation.toLowerCase() === location.toLowerCase())

  return (
    <>
    <AppBar links={MANAGER_LINKS} name={user?.name} onSignOut={logout} />
    <main className="page inventory-page">
      <header className="page-head">
        <h1>Current inventory</h1>
        <p className="lede">Stock on hand and reorder levels. Filter by pantry, freezer, or refrigerator. A saved order reduces the ingredients in its recipe.</p>
        <button type="button" className="secondary" disabled={loading} onClick={() => setRefresh(value => value + 1)}>Refresh inventory</button>
      </header>
      <div className="category-tabs" role="group" aria-label="Storage location">
        {LOCATIONS.map((name) => (
          <button
            key={name}
            type="button"
            className={location === name ? 'category-tab active' : 'category-tab'}
            aria-pressed={location === name}
            onClick={() => setLocation(name)}
          >
            {name}
          </button>
        ))}
      </div>
      <section aria-label="Inventory" aria-busy={loading}>
        {loading && <p role="status">Loading inventory…</p>}
        {error && <p className="error" role="alert">{error} Use Refresh inventory to retry.</p>}
        {!loading && !error && items.length > 0 ? (
          <p role="status">{visible.length} {location === 'All' ? 'items' : `${location.toLowerCase()} items`}.</p>
        ) : null}
        {!loading && !error && (items.length === 0 ? <p role="status">No inventory items found.</p> : visible.length === 0 ? <p role="status">Nothing stored in the {location.toLowerCase()}.</p> : (
          <div className="inventory-table-scroll">
            <table className="inventory-table">
              <caption>Inventory quantities from the live database</caption>
              <thead><tr>
                <th scope="col">Item</th><th scope="col">Store</th><th scope="col">Location</th>
                <th scope="col">Quantity on hand</th><th scope="col">Unit</th>
                <th scope="col">Reorder level</th><th scope="col">Stock status</th>
              </tr></thead>
              <tbody>{visible.map(item => (
                <tr key={item.id}>
                  <th scope="row">{item.name}</th><td>{item.storeId}</td><td>{item.storageLocation}</td>
                  <td>{item.qtyOnHand.toLocaleString()}</td><td>{item.unitOfMeasure}</td>
                  <td>{item.reorderThreshold.toLocaleString()}</td>
                  <td><span className={`pill ${item.qtyOnHand <= item.reorderThreshold ? 'bad' : 'ok'}`}>
                    {item.qtyOnHand <= item.reorderThreshold ? 'Reorder' : 'In stock'}
                  </span></td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        ))}
      </section>
    </main>
    </>
  )
}
