# Sprint 3 Meetings

**Sprint goal (confirmed):** Finish group/shared cart ordering, meet WCAG 2.2 Level AA, and ship the final product, including the menu fix user study 2 actually supported.

**Team-wide definition of done (carried from Sprint 2, still applies):**
- Code works for the story’s acceptance criteria
- Merged to `main` via a reviewed pull request (or equivalent team review)
- Deployed / reachable on the public host (Vercel + Render) when the story needs a live demo path
- Any DB schema or data changes noted in `CHANGELOG.md`
- No secrets committed to GitHub
- No feature regressions on Sprint 1 login / cashier order or Sprint 2 customer browse / My cart / shared cart create and join

**Planned story points:** 26  
(#35 shared cart meals 5, #36 host places one pickup order 5, #37 friends see the placed order 2, #38 sign-out does not close the cart 5, #39 cashier group ticket 3, #40 WCAG 2.2 AA 2, #41 final docs and demo 3, #42 menu layout from user study 2 1)

**Completed story points:** 26  
(#35–#42, all merged to `main` and closed on the board)

**Burn-up snapshot:** `sprint-materials/sprint3-burn-up.jpg`

---

## 1. Sprint planning

- **Date / time:** Sunday, Nov 29, 2026 · 7:30 PM
- **Attendees:** Jack Berry, Nevin Kalloor, Dishant Patel, Ayaan Budhwani
- **Blockers raised:** User study 2 said the group still cannot check out as one ticket, and My cart is hard to find under the shared cart. The public WAVE form does not run our React app, so #40 cannot be a paste-the-URL check.
- **Decisions:**
  - Confirmed the Sprint 3 goal in `sprint-goals.md`
  - Kept the same definition of done; added “no Sprint 2 customer-path regressions”
  - Locked the backlog to issues #35–#42 (26 pts) from `sprint-materials/sprint3-issue-drafts.md`. #42 is the only story added from user study 2
  - Jack owns #36 host checkout and #40 WCAG
  - Nevin owns #35 shared cart meals and #42 menu layout
  - Dishant owns #39 cashier group ticket and #41 docs and demo release
  - Ayaan owns #38 sign-out behavior and #37 friends see the placed order
  - Order of work: #38 and #35 first, then #36, then #37 and #39. #42 can land anytime. #40 after the new screens exist. #41 last
  - Demo target: two customers, one shared cart, one pickup order, one cashier ticket

---

## 2. Daily scrum

- **Date / time:** Monday, Nov 30, 2026 · 8:15 PM
- **Attendees:** Jack Berry, Nevin Kalloor, Dishant Patel, Ayaan Budhwani
- **Blockers raised:** Ayaan — sign-out still calls close-mine, so a host who signs out kills the cart for everyone. Nevin — the shared cart only stores extras, so a Bowl cannot be represented yet. Jack — checkout should not start until a meal can be saved.
- **Decisions:** Ayaan removes the close-on-sign-out call and keeps Leave cart as a local-only action. Nevin adds `shared_cart_meal` with the same side and entree counts as My cart. Dishant reads the ticket query so #39 can start as soon as an order id exists. Jack stays on the checkout design until #35 is on a branch.

---

## 3. Daily scrum

- **Date / time:** Tuesday, Dec 1, 2026 · 8:00 PM
- **Attendees:** Jack Berry, Nevin Kalloor, Dishant Patel, Ayaan Budhwani
- **Blockers raised:** Nevin — premium entrees were going to be priced twice if the size price and the entree price were both added. Ayaan — a friend who already joined still loses the code on refresh if we clear local storage too aggressively.
- **Decisions:** Sides inside a shared meal are $0. Premium entrees keep their upcharge. The join code stays in this browser until Leave or a real close. #42 (My cart above Shared cart, picture cards can add a side, appetizer, or drink) goes in with Nevin’s menu pass so we do not touch the layout twice.

---

## 4. Daily scrum

- **Date / time:** Thursday, Dec 3, 2026 · 8:30 PM
- **Attendees:** Jack Berry, Nevin Kalloor, Dishant Patel, Ayaan Budhwani
- **Blockers raised:** Jack — an empty cart must not become an order, and a second click on Place must not create a second ticket. Ayaan — after checkout the friend refresh was coming back empty because GET treated a placed cart as gone. Dishant — cashier tickets cannot show in-store orders as group tickets.
- **Decisions:** Checkout moves the cart open → placing → placed and stores `order_id`. Calling it again returns that same order. GET keeps returning a placed cart with the order number and subtotal. Tickets are pickup orders only. A placed shared cart is one ticket; a personal pickup is its own ticket.

---

## 5. Daily scrum

- **Date / time:** Friday, Dec 4, 2026 · 8:00 PM
- **Attendees:** Jack Berry, Nevin Kalloor, Dishant Patel, Ayaan Budhwani
- **Blockers raised:** Jack — wave.webaim.org downloads the HTML shell and reports an empty page, so #40 has no result yet. Dishant — the group ticket subtotal has to match the number the host and the friend already see, not a second price calculation.
- **Decisions:** Run WAVE on the page after React has loaded, using the same engine as the browser extension. Ticket subtotal is the saved `orders.total`. Dishant links Pickup tickets from the cashier home. #36 and #37 are far enough along to merge once the empty-cart check is in.

---

## 6. Daily scrum

- **Date / time:** Saturday, Dec 5, 2026 · 7:00 PM
- **Attendees:** Jack Berry, Nevin Kalloor, Dishant Patel, Ayaan Budhwani
- **Blockers raised:** Dishant — the docs hostname was written down before the Cloudflare Pages project existed. Jack — a few labels were under the contrast ratio, and the category filters were not buttons. Nevin — #42 is small but the picture-card add was still going only to My cart.
- **Decisions:** Finish contrast, focus, document titles, and the inventory table scroll for #40, then re-run WAVE. With a shared cart open, sides, appetizers, and drinks can also go to that cart. Docs are a page in `/docs`, published by Cloudflare Pages with no build step. #41 waits until the demo path in the README matches what is actually on `main`.

---

## 7. Sprint retrospective

- **Date / time:** Sunday, Dec 6, 2026 · 8:00 PM
- **Attendees:** Jack Berry, Nevin Kalloor, Dishant Patel, Ayaan Budhwani
- **Blockers raised:** None left on #35–#42. Burn-up snapshot is `sprint-materials/sprint3-burn-up.jpg`.

### What went well
- User study 2 turned into one small story (#42) instead of a redesign. My cart above Shared cart was the change people asked for
- The group path is one story chain and it held: meals, checkout, friends see the order, cashier sees one ticket
- #38 stopped a real demo bug. Signing out no longer closes the cart for the rest of the group
- Meal rules stayed the same as My cart, so a Plate still cannot take a third entree
- #40 was re-run on the loaded pages. The remaining WAVE alert is the join code, and we left it as text on purpose
- Ownership stayed even: Jack 7, Nevin 6, Dishant 6, Ayaan 7

### What did not go well
- Checkout (#36) could not start until meals (#35) existed, so the middle of the sprint stacked up
- The first WAVE attempt on the public form was useless because it never ran the React app
- The docs URL was in the README before the Pages project was actually serving `/docs`
- #39 and #41 both landed on the last day, same late-merge pattern as Sprint 2

### Velocity
- **Planned:** 26 story points
- **Completed:** 26 story points (#35=5, #36=5, #37=2, #38=5, #39=3, #40=2, #41=3, #42=1)
- **Missed:** 0
- Below Sprint 2’s 28 on purpose. We cut scope to the group order, the study fix, accessibility, and the release, and we finished the board

### Takeaways for future sprints
- Do not schedule the checkout story until the cart can hold a real meal
- For a React app, run WAVE after the page has loaded. The public form only sees the empty shell
- Do not put a docs URL in the README until the page loads in a browser
- Keep the last story (#41) as release notes and the demo script, not new features
- One demo path is enough: two customers, one code, one pickup order, one cashier ticket

### Demoable Sprint 3 MVP
1. Customer A signs in, creates a shared cart, and reads the code out
2. Customer B joins, and both add a meal or an extra
3. Customer A places one group pickup order. Both see the order number and subtotal
4. The cashier opens Pickup tickets and sees that order as one ticket
5. Status page shows Connected. Manager can open inventory and sales

Live app: https://team-9-project-3-src.vercel.app/ · API: https://team-9-project-3.onrender.com/ · Docs: https://team-9-project-3.pages.dev/
