# Changelog

All notable changes to the database schema and data set since Project 2 are documented here.

## Sprint 3

**Schema and data changes this sprint** (all in `db/shared-cart.sql`, safe to re-run on a Sprint 2 database):
- New column `shared_cart.order_id` (unique, points at `orders.id`): the pickup order a placed shared cart became.
- New table `shared_cart_meal`: a meal (size) in a shared cart, with who added it.
- New table `shared_cart_meal_item`: the sides and entrees inside a shared cart meal.
- New `shared_cart.status` values `placing` and `placed`, next to `open` and `closed`.
- No changes to the Project 2 tables (`menu_item`, `orders`, `order_item`, and the rest). No new seed data.

- **Sign-out leaves the shared cart open (#38):** Customer sign-out still clears the personal cart and this browser’s join code. It no longer calls `POST /api/shared-carts/close-mine`. The host closes the cart with **Close shared cart**. **Leave cart** only drops the code in that browser. A closed cart still cannot take new items.
- **Friends see a placed group order (#37):** `GET /api/shared-carts/{code}` keeps returning a cart after its status is `placed`, including `orderId` and `orderSubtotal`. The panel shows that order number and subtotal on the existing refresh and hides add and remove. Re-run `db/shared-cart.sql` so `order_id` exists.
- **Shared cart meals (#35):** A shared cart can hold a Bowl, Plate, Bigger Plate, or Kids Meal with the same side and entree counts as My cart. Sides and regular entrees are included in the size price. Premium entrees add their upcharge. Extras use their menu price. Each line shows who added it, the cart shows a subtotal, and you can remove your own line. Re-run `db/shared-cart.sql` for `shared_cart_meal` and `shared_cart_meal_item`.
- **Menu layout (#42):** My cart is above Shared cart. With a shared cart open, picture cards can add a side, appetizer, or drink to that cart.
- **Host places one pickup order (#36):** `POST /api/shared-carts/{code}/checkout` writes one pickup order priced from `menu_item`, sets `shared_cart.order_id`, and marks the cart `placed` so the code stops taking items. Calling it again returns that same order. An empty cart is refused.
- **WCAG 2.2 AA on the live screens (#40):** Each route sets its own document title. Category filters are buttons with a pressed state. Focus stays visible. Faded labels use a darker text color. The cashier menu and status page announce loading and errors. The inventory table scrolls inside itself on a narrow screen.
- **Cashier group ticket (#39):** Added `GET /api/cashier/tickets` (cashier only). It returns the 20 newest pickup orders. A placed shared cart (found through `shared_cart.order_id`) is one group ticket, and its lines come from the cart's meals and items, so each line shows who added it and its price. A personal pickup order is its own ticket, with its meal parts shown as one meal line. The subtotal is the saved `orders.total`, the same number the host and friends see. The cashier opens it from **Pickup tickets** on the cashier home (`/cashier/tickets`). Read only. No schema or data change.
- **Final docs and demo (#41):** Docs page at `docs/index.html`, hosted on Cloudflare Pages from `/docs`. The README has the docs link, the Sprint 3 demo path, and the full database load order. `GET /api/menu` no longer returns the Project 2 placeholder row (id 6, "Appetizer" in category `Category`). The row stays in `menu_item` so old orders still point at it. The status page is now **System status**, and it shows **Checking** while a sleeping API wakes up instead of **Not connected** right away. No schema or data change.

## Sprint 2

- **Customer pickup submit (#22):** Added `POST /api/customer/orders` (customer auth). Places a personal cart as a pickup order (`order_type = pickup`, `status = placed`). Customer UI: **Place pickup order** with order id + subtotal confirmation; empty cart cannot submit.
- **Link orders to Google (#27):** Added `customer.google_subject` (`db/migrations/001-customer-google-subject.sql`). Customer sessions carry the verified Google subject; the first successful pickup creates/finds the `customer` row and sets `orders.customer_id`. Cashier `POST /api/orders` stays guest/`open` as before.
- **Menu pictures (#26):** Added optional `menu_item.image_url` (`db/menu-images.sql`). Seed paths point at official Panda Express product photos under `src/web/public/menu/items/`. `GET /api/menu` returns `imageUrl`. Customer Browse shows item pictures; My cart and Shared cart stay separate labeled sections.
- **Personal cart / meal pricing (#21):** Cashier and customer save use `meals` (size + sides + entrees) plus extra `items`. A side inside a meal is stored with `unit_price` 0 because the size price already includes it. Premium entrees keep their upcharge. Customer cart stays in sessionStorage until pickup submit.
- **Shared cart create (#23):** Added `shared_cart` table (`db/shared-cart.sql`) with `id`, `join_code` (unique 6 character code), `host_email`, `host_name`, `status` (`open`), and `created_at`. Customer endpoints `POST /api/shared-carts` and `GET /api/shared-carts/mine`. Creating a cart returns a short `joinCode`; it does not write to `orders`.
- **Shared cart join + items (#24):** Added `shared_cart_item` (same `db/shared-cart.sql`). Endpoints `POST /api/shared-carts/join`, `GET /api/shared-carts/{code}`, `POST /api/shared-carts/{code}/items`. Host and joiners add items server-side; UI polls for refresh. Run `db/shared-cart.sql` on Neon after deploy so `shared_cart_item` exists.
- **Manager sales summary (#25):** Added `GET /api/manager/sales-summary?days=1|7|30` (manager only). Returns order count, sales total, average order, and the 10 latest orders in that window. Read only. No schema change.

## Sprint 1

- **Hosting/DB decision:** App hosted externally (Vercel + Render). Project 2 Postgres on the TAMU engineering AWS server cannot be used (VPN-only). Migration target: **Neon**.
- **Neon baseline:** Same Project 2 schema in `db/schema.sql`. Demo seed is menu rows only (`db/seed-menu.sql`); full order history can be loaded later from a Project 2 dump.
- **API scaffold:** Javalin service in `src/api` with `GET /api/health` and `GET /api/menu` over JDBC.
- **Web scaffold:** React (Vite) app in `src/web` that calls the API for health + menu.
- **Auth:** Added `employee` table (`db/employee.sql`) mapping Google emails to `cashier` / `manager`. API endpoints `POST /api/auth/google`, `GET /api/auth/me`, and role-gated `/api/cashier/home` + `/api/manager/home`.
- **Create order (Sprint 1):** Added `db/store.sql`, which inserts the one store row (id 1, same as Project 2). The menu seed had no store, and `orders.store_id` must point at a store, so orders could not be saved without it. No table changes.
- **Manager inventory data:** Loaded the 30 Project 2 `inventory_item` rows for store 1 (`db/seed-inventory.sql`). No schema change. The manager inventory screen was empty because Neon had no inventory rows.
- **Create order API:** Added `POST /api/orders` (cashier only). It saves one `orders` row and its `order_item` rows in one transaction. Prices are looked up in `menu_item`, not taken from the browser. Payment is a later story, so a new order is saved with `status = 'open'` and `payment_method = 'pending'`, and `customer_id` is empty (guest order).
- **Shared cart (Sprint 2, #23):** Added a new `shared_cart` table (`db/shared-cart.sql`) with `id`, `join_code` (unique 6 character code), `host_email`, `host_name`, `status` (`open`), and `created_at`. It holds the cart itself only; items in a shared cart come with #24. New API endpoints `POST /api/shared-carts` and `GET /api/shared-carts/mine` (customer only). Creating a shared cart does not write to `orders`.
- **Shared cart items (Sprint 2, #24):** Added a `shared_cart_item` table to `db/shared-cart.sql` (`shared_cart_id`, `menu_item_id`, `added_by_email`, `added_by_name`, `quantity`, `added_at`) and a unique index so one person has one line per menu item per cart; adding the same item again raises its quantity. New customer-only endpoints `POST /api/shared-carts/join`, `GET /api/shared-carts/{code}`, and `POST /api/shared-carts/{code}/items`. A wrong or closed code returns 404. Items are stored server-side and never write to `orders`. Re-run `db/shared-cart.sql` on Neon to add the new table and index.
- **Create order:** Added `db/store.sql`, which inserts the one store row (id 1, same as Project 2). `POST /api/orders` (cashier only) saves one `orders` row and its `order_item` rows in one transaction. Prices are looked up in `menu_item`. New orders use `status = 'open'` and `payment_method = 'pending'`.
- **Manager inventory data:** Loaded the 30 Project 2 `inventory_item` rows for store 1 (`db/seed-inventory.sql`). No schema change.
