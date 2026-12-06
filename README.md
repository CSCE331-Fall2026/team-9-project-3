# Team 9 — Panda Express POS Web App

A publicly hosted web POS and ordering system for Panda Express that supports cashiers, managers, and customers, including shared group carts for pickup orders.

## Live Links
- **Deployed app:** https://team-9-project-3-src.vercel.app/
- **API:** https://team-9-project-3.onrender.com
- **Documentation:** TBD
- **Project board (backlog + burn-up):** https://github.com/orgs/CSCE331-Fall2026/projects/28/views/1

## Current sprint

Sprint 2 is closed. Planned **28** points (#21–#27); completed **28**. Sprint 3 is planned at **26** points (#35–#42), under Sprint 2’s velocity. Owners: Jack #36+#40, Nevin #35+#42, Dishant #39+#41, Ayaan #37+#38. Demo target: two customers on one shared cart, the host places one pickup order, and friends and the cashier see that group ticket. User study 2 also adds a 1-point menu fix (#42): My cart above Shared cart, and add shared items from the picture cards. Stories: `sprint-materials/sprint3-issue-drafts.md`. Goals: `sprint-materials/sprint-goals.md`. Study: `sprint-materials/user-study-2.md`. Sprint 2 record: `sprint-materials/sprint2-meetings.md`, `sprint-materials/sprint2-burn-up.jpg`. Board: link above. Apply the database scripts in the Sprint 3 demo section before deploying these changes.

## Roles
| Name | Role |
|------|------|
| Jack Berry | Project Manager & Full-stack |
| Nevin Kalloor | Front-end Lead |
| Dishant Patel | Front-end Lead |
| Ayaan Budhwani | Back-end Lead |

## Novel Feature
**What it is:** Group / shared cart ordering. Customers can create or join a shared order with a short code or link, each person adds their own items to one cart in real time, and one person submits a single pickup order when the group is ready.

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
Follow `db/README.md` to create a Neon project and load `db/schema.sql` + `db/seed-menu.sql` + `db/store.sql` (orders need the store row).  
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

Shared cart (customer sign-in required): `POST /api/shared-carts` creates one and returns its `joinCode` (or the open cart the customer already hosts). `GET /api/shared-carts/mine` returns the hosted open cart, the most recent placed cart, or `null`. `POST /api/shared-carts/join` with `{"joinCode": "K7QM4P"}` joins a cart (404 for a wrong or closed code). `GET /api/shared-carts/{code}` returns the cart and its items. `POST /api/shared-carts/{code}/items` with `{"menuItemId": 24}` adds an extra. Use `/meals` with `sizeId`, `sideIds`, and `entreeIds` to add a meal, `/remove` with the returned `lineId` to remove a line, and `/checkout` to place an order as host. The cashier reads group tickets from `GET /api/cashier/group-orders`. Needs `db/shared-cart.sql` loaded.

Sales summary (manager sign-in required): `GET /api/manager/sales-summary?days=7` returns the order count, sales total, average order, and latest orders for the last 1, 7, or 30 days. The page is `/manager/sales`.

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

## Deploy (Sprint 1)
1. Neon: create DB, run schema + seed, copy connection string.
2. Render: create Web Service from this repo, root `src/api`, Docker runtime, set `DATABASE_URL`.
3. Vercel: import repo, root `src/web`, set `VITE_API_URL` to the Render URL, redeploy.
4. Update the Live Links above with the Vercel and Render URLs.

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

## Sprint 3 group pickup demo

Use two separate browser profiles, each signed into a different customer Google
account. Use a third profile signed into an employee account with the cashier role.

1. On the host’s menu, confirm **My cart** is above **Shared cart**. Create a
   shared cart and give the displayed code to the friend. The friend enters
   it under **Have a code from a friend?** and joins.
2. On the picture cards, add a Plate, Fried Rice, Honey Walnut Shrimp and
   Original Orange Chicken to the shared meal. Select **Add meal to shared
   cart**. With the seed prices the subtotal is $12.00, including the premium
   entrée and the included side. The friend adds a Drink for a $14.50 subtotal.
   Remove it and add it again to check both customers see the subtotal update.
3. Sign the host out. Have the friend add or remove an item, then sign the host
   back in. Check the host sees the same code and current items.
4. Select **Place group pickup order** as the host. Both customers should see
   the same order number and subtotal. The friend’s panel updates on its next
   refresh, normally within five seconds.
5. Open **Cashier → Menu → Group pickups** and select **Refresh group pickups**.
   Expand the matching order number. It should appear once with the group’s
   combined items, prices, and subtotal.

Run the database scripts before deploying the matching API and web client.
For an existing database, use the same configured connection as Render:

```bash
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f db/migrations/001-customer-google-subject.sql
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f db/shared-cart.sql
```

Confirm the API health check, then run the demo on the deployed app. For the
WCAG 2.2 AA release check, include manual keyboard, zoom/reflow, and screen
reader checks on the deployed screens, including Google sign-in, live order
announcements, and the cashier ticket. Record the observed results and link the
demo in the release notes.
