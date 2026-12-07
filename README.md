# Team 9 — Panda Express POS Web App

A publicly hosted web POS and ordering system for Panda Express that supports cashiers, managers, and customers, including shared group carts for pickup orders.

## Live Links
- **Deployed app:** https://team-9-project-3-src.vercel.app/
- **API:** https://team-9-project-3.onrender.com
- **Documentation:** https://team-9-project-3.pages.dev (Cloudflare Pages, built from `/docs`): demo guide, JavaDoc for the API (`/api/`), and JSDoc for the web app (`/web/`)
- **System status:** https://team-9-project-3-src.vercel.app/status
- **Project board (backlog + burn-up):** https://github.com/orgs/CSCE331-Fall2026/projects/28/views/1

## Current sprint

Sprint 3 is the final sprint: issues #35–#42, 26 points. It finishes the novel feature. Two customers share one cart, the host places it as one pickup order, friends see that it was placed, and the cashier opens it as one group ticket. It also covers the WCAG 2.2 AA pass (#40), the menu fix from user study 2 (#42), and these final docs (#41). Stories: `sprint-materials/sprint3-issue-drafts.md`. Goals: `sprint-materials/sprint-goals.md`. Study: `sprint-materials/user-study-2.md`. Board: link above.

## Sprint 3 demo path

You need two customer Google accounts and one cashier account (an email in the `employee` table).

1. Open the status page and wait for **Connected**. The free Render API sleeps when idle and can take up to a minute to wake up.
2. Customer A signs in at `/customer/login` and selects **Create shared cart**.
3. Customer B signs in at `/customer/login` in another browser, types the code, and selects **Join cart**.
4. Both add food to the shared cart (a meal or an extra). Each line shows who added it, and both see the same subtotal.
5. Customer A selects **Place group pickup order**. Both customers see the order number.
6. The cashier signs in at `/login` and opens **Pickup tickets** from the cashier home. The group order is one ticket with each line, who added it, the price, and the same subtotal.

## Roles
| Name | Role |
|------|------|
| Jack Berry | Project Manager & Full-stack |
| Nevin Kalloor | Front-end Lead |
| Dishant Patel | Front-end Lead |
| Ayaan Budhwani | Back-end Lead |

## Novel Feature
**What it is:** Group / shared cart ordering. Customers can create or join a shared order with a short code, each person adds their own items to one cart in real time, and one person submits a single pickup order when the group is ready.

**Motivation:** Groups often struggle to collect everyone’s picks into one ticket, which slows the line and causes wrong or incomplete orders. This feature helps **customers** order together without phone-tag, and gives **cashiers** one clean group ticket instead of several partial ones.

## Tech Stack
- **Front-end:** React (Vite) in `src/web`, hosted on Vercel
- **Back-end:** Java/JDBC + Javalin HTTP API in `src/api`, hosted on Render
- **Database:** PostgreSQL on Neon (migrated from Project 2 TAMU/AWS DB)
- **Documentation:** Cloudflare Pages (from `/docs`)
- **Authentication:** Google OAuth2 (Sprint 1 stories)

## Repo layout
```
src/web/     React + Vite front-end
src/api/     Javalin API (Dockerfile for Render)
db/          Neon schema + menu seed (see db/README.md)
```

## Local development

### Database
Follow `db/README.md` to create a Neon project and load the scripts in this order: `db/schema.sql`, `db/seed-menu.sql`, `db/store.sql` (orders need the store row), `db/seed-inventory.sql`, `db/seed-recipes.sql`, `db/menu-images.sql`, `db/migrations/001-customer-google-subject.sql`, `db/shared-cart.sql`, then the Project 2 order history: `db/migrations/002-project2-order-history.sql` and `db/seed-order-history.sql`.  
For employee Google login, also run `db/employee.sql` (see `docs/google-oauth-setup.md`).

### API
```bash
cd src/api
export DATABASE_URL='postgres://USER:PASS@HOST/DB?sslmode=require'
export GOOGLE_CLIENT_ID='YOUR_CLIENT_ID.apps.googleusercontent.com'
export SESSION_SECRET='long-random-string'
./mvnw -DskipTests package
java -jar target/team9-api.jar
```
Health: `http://localhost:8080/api/health` · Menu: `http://localhost:8080/api/menu`

Create order (cashier sign-in required): `POST /api/orders` with `{"items": [{"menuItemId": 2, "quantity": 1}]}`. Returns the new `orderId` and `subtotal`.

Shared cart (customer sign-in required): `POST /api/shared-carts` creates one and returns its `joinCode`. `GET /api/shared-carts/mine` returns the open cart this customer hosts, or `null`. `POST /api/shared-carts/join` with `{"joinCode": "K7QM4P"}` joins a cart (404 for a wrong or closed code). `GET /api/shared-carts/{code}` returns the cart, extra items, meals, and subtotal, including a cart whose group order was already placed (`orderId`, `orderSubtotal`). `POST /api/shared-carts/{code}/items` adds a side, appetizer, or drink. `POST /api/shared-carts/{code}/meals` adds a meal (`sizeId`, `sideIds`, `entreeIds`). The host places one pickup order with `POST /api/shared-carts/{code}/checkout`. Sign-out does not close the cart. The host closes an open cart with `POST /api/shared-carts/close-mine`. Needs `db/shared-cart.sql` loaded.

Sales summary (manager sign-in required): `GET /api/manager/sales-summary?days=7` returns the order count, sales total, average order, totals by day, and latest orders for the last 1, 7, or 30 days. `days=0` covers all order history, including the 91,500 Project 2 orders, with totals by month. The page is `/manager/sales`, and **Download report** saves the window on screen as a CSV file.

Pickup tickets (cashier sign-in required): `GET /api/cashier/tickets` returns the 20 newest pickup orders. A placed shared cart is one group ticket with each line, who added it, and its price. A personal pickup order is its own ticket. The page is `/cashier/tickets`, linked from the cashier home.

### Web
```bash
cd src/web
cp .env.example .env.local
# set VITE_API_URL=http://localhost:8080
# set VITE_GOOGLE_CLIENT_ID to the same Google client ID
npm install
npm run dev
```

Employee login lives at `/login`. Cashier/manager homes are protected routes.

## Deploy
1. Neon: create DB, run schema + seed, copy connection string.
2. Render: create Web Service from this repo, root `src/api`, Docker runtime, set `DATABASE_URL`.
3. Vercel: import repo, root `src/web`, set `VITE_API_URL` to the Render URL, redeploy.
4. Cloudflare Pages: create a Pages project from this repo with no framework and no build command, and set the build output directory to `docs`. It serves `docs/index.html` and redeploys on every push to `main`. Ours is `team-9-project-3` (set up Dec 6, 2026).
5. Update the Live Links above with the Vercel, Render, and Cloudflare Pages URLs.

## Customer menu browsing

Open `/customer/login` and sign in with Google, then browse `/menu`.
Customer Google accounts do not need an employee record. The API issues a
customer session for browsing and checkout.
Employee-only inventory and order endpoints reject customer sessions.

The menu reads available items from the live database through `GET /api/menu`
(includes optional `imageUrl`). Customer `/menu` has three clear areas:
**Browse** (picture cards), **My cart** (personal session cart), and
**Shared cart** (group code). The menu opens on sizes. A bowl, plate, bigger
plate, kids meal, or a la carte meal has a fixed number of sides and entrees.
You cannot add extra entrees onto a full meal. Sides and regular entrees are
included in the size price; premium entrees add their upcharge. Apps, drinks,
and a side ordered on its own are charged separately. The personal cart stays
in the browser session until a pickup order is placed. Cashiers save the same
kind of meal. Needs `db/menu-images.sql` (or a fresh seed) for picture paths.
The menu API remains public for existing menu integrations.

To verify: sign in as a customer, confirm Browse cards show pictures, My cart
and Shared cart are labeled separately, choose Plate, add 1 side and 2 entrees,
and check the subtotal is the plate price plus any premium. A third entree
should be refused. Refresh and confirm the meal is still there, then select
**Place pickup order** and check the order number and subtotal. Sign in as a
cashier and save the same kind of meal. Sign out and open
`/menu` again; it should redirect to customer sign-in.
Local preview still requires Google OAuth configuration and a running API.

The API links pickup orders to the verified Google account ID in the signed
customer session. Each account gets a customer record on its first successful
pickup order. If the email already belongs to an older customer record without
a Google account ID, checkout directs the customer to the store for help.

For existing databases, run this migration before deploying the API:

```bash
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f db/migrations/001-customer-google-subject.sql
```

Customers with sessions issued before this change need to sign in again.
