/**
 * Helpers for the manager sales screen: windows, CSV export, and relative times.
 * @module lib/sales
 */

/**
 * The time windows a manager can pick, in days, with their button labels. 0 days means all
 * order history, including the Project 2 orders, totaled by month instead of by day.
 */
export const SALES_WINDOWS = [
  { days: 1, label: 'Last 24 hours' },
  { days: 7, label: 'Last 7 days' },
  { days: 30, label: 'Last 30 days' },
  { days: 0, label: 'All history' },
]

/**
 * Downloads the summary on screen as a CSV file named `panda-sales-{days}d.csv` (or
 * `panda-sales-all.csv`). The file has the window totals, one row per day (per month for all
 * history), then the recent orders.
 *
 * @param {{days: number, orderCount: number, salesTotal: number, averageOrder: number, daily: (Array<object>|undefined), recentOrders: (Array<object>|undefined)}} summary
 *   reply from `fetchSalesSummary`
 * @returns {void}
 */
export function downloadSalesReport(summary) {
  const lines = [
    'Panda Express sales report',
    `Window,${windowLabel(summary.days)}`,
    `Orders,${summary.orderCount}`,
    `Sales total,${Number(summary.salesTotal).toFixed(2)}`,
    `Average order,${Number(summary.averageOrder).toFixed(2)}`,
    '',
    `${periodLabel(summary.days)},Orders,Sales`,
  ]
  for (const day of summary.daily || []) {
    lines.push(`${day.day},${day.orderCount},${Number(day.salesTotal).toFixed(2)}`)
  }
  lines.push('', 'Order,Placed,Type,Status,Total')
  for (const order of summary.recentOrders || []) {
    lines.push(`${order.id},${timeAgo(order.minutesAgo)},${order.orderType},${order.status},${Number(order.total).toFixed(2)}`)
  }
  const file = new Blob([`${lines.join('\n')}\n`], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(file)
  const link = document.createElement('a')
  link.href = url
  link.download = summary.days === 0 ? 'panda-sales-all.csv' : `panda-sales-${summary.days}d.csv`
  link.click()
  URL.revokeObjectURL(url)
}

/**
 * Finds the label for a window length.
 *
 * @param {number} days window length
 * @returns {string} for example "Last 7 days"
 */
export function windowLabel(days) {
  const match = SALES_WINDOWS.find((window) => window.days === days)
  return match ? match.label : `Last ${days} days`
}

/**
 * Names the period each row of the orders-by-period table covers.
 *
 * @param {number} days window length; 0 is all history
 * @returns {string} "Month" for all history, otherwise "Day"
 */
export function periodLabel(days) {
  return days === 0 ? 'Month' : 'Day'
}

/**
 * Describes the window inside a sentence, such as a table caption.
 *
 * @param {number} days window length; 0 is all history
 * @returns {string} for example "in the last 7 days" or "across all order history"
 */
export function windowPhrase(days) {
  return days === 0 ? 'across all order history' : `in the ${windowLabel(days).toLowerCase()}`
}

/**
 * Turns minutes into short text like "just now", "5 min ago", "3 hr ago", or "2 days ago".
 *
 * @param {number} minutes minutes since the order
 * @returns {string} relative time
 */
export function timeAgo(minutes) {
  if (minutes < 1) {
    return 'just now'
  }
  if (minutes < 60) {
    return `${minutes} min ago`
  }
  const hours = Math.floor(minutes / 60)
  if (hours < 24) {
    return `${hours} hr ago`
  }
  const days = Math.floor(hours / 24)
  return days === 1 ? '1 day ago' : `${days} days ago`
}
