/**
 * Top of the React app: the providers and the route table. Every screen except
 * `/login`, `/customer/login`, and `/status` sits behind {@link ProtectedRoute} with the roles
 * that may open it.
 * @module App
 */

import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { GoogleOAuthProvider } from '@react-oauth/google'
import { AuthProvider } from './auth/AuthContext'
import ProtectedRoute from './auth/ProtectedRoute'
import CashierMenu from './pages/CashierMenu'
import CashierTickets from './pages/CashierTickets'
import CustomerMenu from './pages/CustomerMenu'
import LoginPage from './pages/LoginPage'
import RoleHome from './pages/RoleHome'
import ManagerInventory from './pages/ManagerInventory'
import ManagerSales from './pages/ManagerSales'
import StatusPage from './pages/StatusPage'
import TranslateBar from './components/TranslateBar'
import './App.css'

/**
 * Google OAuth web client id from `VITE_GOOGLE_CLIENT_ID`; an empty string disables Google sign-in.
 */
const googleClientId = import.meta.env.VITE_GOOGLE_CLIENT_ID || ''

/**
 * Maps each URL to its page and the roles allowed to open it. `/` and any unknown path
 * redirect to `/login`.
 *
 * @returns {JSX.Element} the route table
 */
function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/login" replace />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/status" element={<StatusPage />} />
      <Route path="/customer/login" element={<LoginPage customer />} />
      <Route path="/menu" element={(
        <ProtectedRoute roles={['customer']}>
          <CustomerMenu />
        </ProtectedRoute>
      )} />
      <Route
        path="/cashier/menu"
        element={(
          <ProtectedRoute roles={['cashier']}>
            <CashierMenu />
          </ProtectedRoute>
        )}
      />
      <Route
        path="/cashier/tickets"
        element={(
          <ProtectedRoute roles={['cashier']}>
            <CashierTickets />
          </ProtectedRoute>
        )}
      />
      <Route
        path="/cashier"
        element={(
          <ProtectedRoute roles={['cashier']}>
            <RoleHome role="cashier" />
          </ProtectedRoute>
        )}
      />
      <Route
        path="/manager"
        element={(
          <ProtectedRoute roles={['manager']}>
            <RoleHome role="manager" />
          </ProtectedRoute>
        )}
      />
      <Route
        path="/manager/inventory"
        element={(
          <ProtectedRoute roles={['manager']}>
            <ManagerInventory />
          </ProtectedRoute>
        )}
      />
      <Route
        path="/manager/sales"
        element={(
          <ProtectedRoute roles={['manager']}>
            <ManagerSales />
          </ProtectedRoute>
        )}
      />
      <Route path="*" element={<Navigate to="/login" replace />} />
    </Routes>
  )
}

/**
 * Root component. Wraps the routes in the Google sign-in provider, the session provider
 * ({@link AuthProvider}), and the router, and shows the translate bar on every page.
 *
 * @returns {JSX.Element} the whole app
 */
export default function App() {
  return (
    <GoogleOAuthProvider clientId={googleClientId}>
      <AuthProvider>
        <BrowserRouter>
          <TranslateBar />
          <AppRoutes />
        </BrowserRouter>
      </AuthProvider>
    </GoogleOAuthProvider>
  )
}
