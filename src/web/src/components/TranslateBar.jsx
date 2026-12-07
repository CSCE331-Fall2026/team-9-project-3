/**
 * Google's website translator. One control for every screen, including sign-in. A chosen
 * language is reapplied after a route change because this is a single-page app.
 * @module components/TranslateBar
 */

import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'

/**
 * Reads the language Google Translate saved in its `googtrans` cookie.
 *
 * @returns {string} language code such as "es", or "" for English or none
 */
function savedLanguage() {
  const match = document.cookie.match(/(?:^|; )googtrans=\/[^/]+\/([^;]+)/)
  return match && match[1] !== 'en' ? match[1] : ''
}

/**
 * Selects a language in Google's dropdown and makes it translate the whole page again.
 * Google skips text added after its last pass, and choosing the same language again does
 * nothing, so this passes through another language first in the same tick (nothing shows).
 *
 * @param {string} lang language code
 * @returns {boolean} true if the dropdown exists and was set
 */
function applyLanguage(lang) {
  const combo = document.querySelector('.goog-te-combo')
  if (!combo || !lang) return false
  combo.value = lang === 'fr' ? 'de' : 'fr'
  combo.dispatchEvent(new Event('change'))
  combo.value = lang
  combo.dispatchEvent(new Event('change'))
  return true
}

/**
 * Creates Google's translate widget once, after its script has loaded.
 *
 * @returns {void}
 */
function mountTranslate() {
  const host = document.getElementById('google_translate_element')
  if (!host || host.childElementCount > 0 || !window.google?.translate?.TranslateElement) {
    return
  }
  new window.google.translate.TranslateElement(
    { pageLanguage: 'en', autoDisplay: false },
    'google_translate_element',
  )
}

/**
 * Gives Google's hidden translation-feedback inputs an accessible name. Google injects five
 * unlabeled text inputs (`goog-gt-votingInput…`) that WAVE reports as missing form labels.
 *
 * @returns {boolean} true once those inputs exist and are labeled
 */
function labelGoogleFields() {
  const inputs = document.querySelectorAll('input[id^="goog-gt-votingInput"]')
  inputs.forEach((input) => {
    if (!input.hasAttribute('aria-label')) {
      input.setAttribute('aria-label', `Google Translate feedback: ${input.name}`)
    }
  })
  return inputs.length > 0
}

/**
 * Reports whether a DOM change came from the app rather than from Google. Google swaps
 * translated text into `<font>` elements and redraws its own widget, so those are ignored.
 *
 * @param {MutationRecord} mutation one change seen by the observer
 * @returns {boolean} true when the app added or changed content
 */
function isAppChange(mutation) {
  const target = mutation.target.nodeType === 1 ? mutation.target : mutation.target.parentElement
  if (!target || target.closest('font, .translate-bar')) return false
  if (mutation.type === 'characterData') return true
  // Google puts bare text nodes back when it re-translates; the app adds elements.
  return [...mutation.addedNodes].some((node) => node.nodeType === 1 && node.nodeName !== 'FONT')
}

/**
 * Loads Google's translate script once and labels the hidden inputs Google adds. While a
 * language other than English is chosen, it re-applies that language after each route change
 * and whenever the app later fills in content (data that loads after the page opens), so
 * tables, status lines, and errors are translated too.
 *
 * @returns {JSX.Element} the labelled translate control
 */
export default function TranslateBar() {
  const { pathname } = useLocation()

  useEffect(() => {
    // Google adds its feedback form some time after the widget loads, so watch until it appears.
    const observer = new MutationObserver(() => {
      if (labelGoogleFields()) observer.disconnect()
    })
    if (!labelGoogleFields()) observer.observe(document.body, { childList: true, subtree: true })
    return () => observer.disconnect()
  }, [])

  useEffect(() => {
    window.googleTranslateElementInit = mountTranslate
    if (window.google?.translate?.TranslateElement) {
      mountTranslate()
      return undefined
    }
    if (document.getElementById('google-translate-script')) {
      return undefined
    }
    const script = document.createElement('script')
    script.id = 'google-translate-script'
    script.src = 'https://translate.google.com/translate_a/element.js?cb=googleTranslateElementInit'
    script.async = true
    document.body.appendChild(script)
    return undefined
  }, [])

  useEffect(() => {
    let tries = 0
    const timer = window.setInterval(() => {
      tries += 1
      const combo = document.querySelector('.goog-te-combo')
      const lang = combo?.value || savedLanguage()
      if (combo && lang && applyLanguage(lang)) {
        window.clearInterval(timer)
      } else if (tries > 20) {
        window.clearInterval(timer)
      }
    }, 250)
    return () => window.clearInterval(timer)
  }, [pathname])

  useEffect(() => {
    const root = document.getElementById('root')
    if (!root) return undefined
    let timer = 0
    const observer = new MutationObserver((mutations) => {
      const lang = document.querySelector('.goog-te-combo')?.value || savedLanguage()
      if (!lang || lang === 'en' || !mutations.some(isAppChange)) return
      window.clearTimeout(timer)
      // Wait for the app to settle, then translate once.
      timer = window.setTimeout(() => applyLanguage(lang), 400)
    })
    observer.observe(root, { childList: true, subtree: true, characterData: true })
    return () => {
      observer.disconnect()
      window.clearTimeout(timer)
    }
  }, [])

  return (
    <div className="translate-bar">
      <span className="translate-bar__label" id="translate-label">Translate</span>
      <div id="google_translate_element" aria-labelledby="translate-label" />
    </div>
  )
}
