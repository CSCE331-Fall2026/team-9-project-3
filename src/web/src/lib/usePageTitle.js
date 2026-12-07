/**
 * Hook that keeps the browser tab title in step with the page.
 * @module lib/usePageTitle
 */

import { useEffect } from 'react'

/**
 * Sets `document.title` whenever `title` changes, so each screen has a unique title for
 * screen readers and browser history (WCAG 2.4.2).
 *
 * @param {string} title text for the tab
 * @returns {void}
 */
export function usePageTitle(title) {
  useEffect(() => {
    document.title = title
  }, [title])
}
