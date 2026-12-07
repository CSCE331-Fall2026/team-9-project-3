/**
 * Route guard that keeps each screen to the roles allowed to use it.
 * @module auth/ProtectedRoute
 */

import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext'

/**
 * Shows its children only to a signed-in user with an allowed role. While the session is
 * being checked it shows "Checking sign-in…". A signed-out visitor goes to `/customer/login` for
 * customer screens or `/login` otherwise. A signed-in user with the wrong role goes to their own
 * home (`/menu`, `/manager`, or `/cashier`).
 *
 * @param {{children: React.ReactNode, roles: (string[]|undefined)}} props page to protect and the roles that may see it
 * @returns {JSX.Element} the page, a loading message, or a redirect
 */
export default function ProtectedRoute({ children, roles }) {
  const { user, loading } = useAuth()
  const location = useLocation()

  if (loading) {
    return <main className="page"><p>Checking sign-in…</p></main>
  }

  if (!user) {
    return <Navigate to={roles?.includes('customer') ? '/customer/login' : '/login'} replace state={{ from: location.pathname }} />
  }

  if (roles && !roles.includes(user.role)) {
    return <Navigate to={user.role === 'customer' ? '/menu' : user.role === 'manager' ? '/manager' : '/cashier'} replace />
  }

  return children
}
