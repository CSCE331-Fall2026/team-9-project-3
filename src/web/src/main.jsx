/**
 * Browser entry point. Loads the global styles and mounts {@link App} into the
 * `#root` element inside React StrictMode, which runs effects twice in development to catch
 * missing cleanups.
 * @module main
 */

import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.jsx'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
