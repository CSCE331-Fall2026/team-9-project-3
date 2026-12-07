/**
 * Sign-in page for employees (`/login`) and customers (`/customer/login`).
 * @module pages/LoginPage
 */

import { GoogleLogin } from '@react-oauth/google'
import { useLayoutEffect, useRef, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { usePageTitle } from '../lib/usePageTitle'

/**
 * Picks where a user lands after sign-in.
 *
 * @param {string} role `"customer"`, `"manager"`, or `"cashier"`
 * @returns {string} `/menu`, `/manager`, or `/cashier`
 */
function homeForRole(role) {
  return role === 'customer' ? '/menu' : role === 'manager' ? '/manager' : '/cashier'
}

/**
 * Shows the Google sign-in button sized to its card, and sends a user who is already signed in
 * to their home. After sign-in it returns to the page that asked for it, or the role's home.
 * Shows an error when the client id is missing or Google or the API refuses the account.
 *
 * @param {{customer: (boolean|undefined)}} props `customer` true for the customer sign-in
 * @returns {JSX.Element} the page, or a redirect
 */
export default function LoginPage({ customer = false }) {
  const { user, loading, error, setError, loginWithGoogleIdToken } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID
  const signInRef = useRef(null)
  const [buttonWidth, setButtonWidth] = useState(null)
  usePageTitle(customer ? 'Customer sign-in · Panda Express' : 'Employee sign-in · Panda Express')

  useLayoutEffect(() => {
    const el = signInRef.current
    if (!el) return undefined
    /**
     * Fits the Google button to the card width (200 to 400 pixels), ignoring changes under 4 pixels.
     *
     * @returns {void}
     */
    const fit = () => {
      const next = Math.max(200, Math.min(400, Math.floor(el.clientWidth)))
      setButtonWidth((current) => (current != null && Math.abs(current - next) < 4 ? current : next))
    }
    fit()
    const observer = new ResizeObserver(fit)
    observer.observe(el)
    return () => observer.disconnect()
  }, [])

  if (!loading && user) {
    return <Navigate to={homeForRole(user.role)} replace />
  }

  /**
   * Exchanges the Google credential for a session and navigates on.
   *
   * @param {{credential: string}} response reply from the Google button
   * @returns {Promise<void>}
   */
  async function handleSuccess(response) {
    try {
      const nextUser = await loginWithGoogleIdToken(response.credential, customer)
      const redirectTo = location.state?.from || homeForRole(nextUser.role)
      navigate(redirectTo, { replace: true })
    } catch (err) {
      setError(String(err.message || err))
    }
  }

  return (
    <main className="page login-page">
      <section className="login-card">
        <p className="brand notranslate">Team 9 · Panda Express POS</p>
        <h1>{customer ? 'Customer' : 'Employee'} sign in</h1>
        <p className="lede">
          {customer
            ? 'Use your Google account to browse the menu and add items to your cart.'
            : 'Use your Google account. Access is limited to emails listed as cashier or manager.'}
        </p>
        <div className="login-card__signin" ref={signInRef}>
          {!clientId ? (
            <p className="error" role="alert">
              Missing <code>VITE_GOOGLE_CLIENT_ID</code>. Add it to your local env and Vercel.
            </p>
          ) : buttonWidth ? (
            <GoogleLogin
              onSuccess={handleSuccess}
              onError={() => setError('Google sign-in was cancelled or failed.')}
              useOneTap={false}
              width={String(buttonWidth)}
            />
          ) : null}
          {error ? <p className="error" role="alert">{error}</p> : null}
        </div>
        <p className="login-switch">
          <Link className="text-link" to={customer ? '/login' : '/customer/login'}>
            {customer ? 'Employee sign in' : 'Customer sign in'}
          </Link>
        </p>
      </section>
    </main>
  )
}
