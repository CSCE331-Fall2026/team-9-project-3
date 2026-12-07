/**
 * Manager sales screen at `/manager/sales`.
 * @module pages/ManagerSales
 */

import { useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import AppBar, { MANAGER_LINKS } from '../components/AppBar'
import { usePageTitle } from '../lib/usePageTitle'
import { useSalesSummary } from '../hooks/useSalesSummary'
import { formatMoney } from '../lib/order'
import { downloadSalesReport, periodLabel, SALES_WINDOWS, timeAgo, windowPhrase } from '../lib/sales'
import '../components/menu.css'
import '../components/sales.css'

/**
 * Shows order count, sales total, and average order for the chosen window (last 24 hours,
 * 7 days, 30 days, or all history including Project 2), then a table per day (per month for
 * all history) and the most recent orders. The numbers come from the
 * database. Download report saves the same data as a CSV file.
 *
 * @returns {JSX.Element} the page
 */
export default function ManagerSales() {
  const { token, user, logout } = useAuth()
  usePageTitle('Sales · Panda Express')
  const [days, setDays] = useState(1)
  const { summary, loading, error, refresh } = useSalesSummary(days, token)

  return (
    <>
    <AppBar links={MANAGER_LINKS} name={user?.name} onSignOut={logout} />
    <main className="page sales-page">
      <header className="page-head">
        <h1>Sales summary</h1>
        <p className="lede">How the store is doing. Pick a time window, then download the report.</p>
        <div className="actions">
          <button type="button" className="secondary" disabled={loading} onClick={refresh}>
            Refresh
          </button>
          <button
            type="button"
            className="secondary"
            disabled={loading || !summary}
            onClick={() => downloadSalesReport(summary)}
          >
            Download report
          </button>
        </div>
      </header>

      <div className="category-tabs" role="group" aria-label="Time window">
        {SALES_WINDOWS.map((window) => (
          <button
            key={window.days}
            type="button"
            className={days === window.days ? 'category-tab active' : 'category-tab'}
            aria-pressed={days === window.days}
            onClick={() => setDays(window.days)}
          >
            {window.label}
          </button>
        ))}
      </div>

      <section aria-label="Sales summary" aria-busy={loading}>
        {loading ? <p role="status">Loading sales…</p> : null}
        {error ? <p className="error" role="alert">{error} Use Refresh to try again.</p> : null}

        {!loading && summary ? (
          <>
            <div className="sales-stats">
              <div className="sales-stat">
                <span className="sales-stat__label">Orders</span>
                <span className="sales-stat__value">{summary.orderCount.toLocaleString()}</span>
              </div>
              <div className="sales-stat">
                <span className="sales-stat__label">Sales total</span>
                <span className="sales-stat__value">{formatMoney(summary.salesTotal)}</span>
              </div>
              <div className="sales-stat">
                <span className="sales-stat__label">Average order</span>
                <span className="sales-stat__value">{formatMoney(summary.averageOrder)}</span>
              </div>
            </div>

            {(summary.daily || []).length > 0 ? (
            <>
            <h2 className="sales-heading">Orders by {periodLabel(summary.days).toLowerCase()}</h2>
              <div className="inventory-table-scroll">
                <table className="inventory-table">
                  <caption>Orders and sales by {periodLabel(summary.days).toLowerCase()} {windowPhrase(summary.days)}</caption>
                  <thead>
                    <tr>
                      <th scope="col">{periodLabel(summary.days)}</th>
                      <th scope="col">Orders</th>
                      <th scope="col">Sales</th>
                    </tr>
                  </thead>
                  <tbody>
                    {summary.daily.map((day) => (
                      <tr key={day.day}>
                        <th scope="row">{day.day}</th>
                        <td>{day.orderCount.toLocaleString()}</td>
                        <td>{formatMoney(day.salesTotal)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
            ) : null}

            <h2 className="sales-heading">Most recent orders</h2>
            {summary.recentOrders.length === 0 ? (
              <p role="status">No orders {windowPhrase(summary.days)}.</p>
            ) : (
              <div className="inventory-table-scroll">
                <table className="inventory-table">
                  <caption>
                    Latest {summary.recentOrders.length} orders {windowPhrase(summary.days)}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">Order</th>
                      <th scope="col">Placed</th>
                      <th scope="col">Type</th>
                      <th scope="col">Status</th>
                      <th scope="col">Total</th>
                    </tr>
                  </thead>
                  <tbody>
                    {summary.recentOrders.map((order) => (
                      <tr key={order.id}>
                        <th scope="row">#{order.id}</th>
                        <td>{timeAgo(order.minutesAgo)}</td>
                        <td>{order.orderType}</td>
                        <td>{order.status}</td>
                        <td>{formatMoney(order.total)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </>
        ) : null}
      </section>
    </main>
    </>
  )
}
