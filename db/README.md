# Database (Neon)

Project 3 hosts externally, so Postgres lives on **Neon** (not the TAMU VPN host).

## One-time setup

1. Create a free project at [https://console.neon.tech](https://console.neon.tech).
2. Copy the connection string (`postgres://...`). Prefer the **pooled** URL for the API.
3. From this repo root, load schema + menu seed:

```bash
psql "$DATABASE_URL" -f db/schema.sql
psql "$DATABASE_URL" -f db/seed-menu.sql
psql "$DATABASE_URL" -f db/store.sql
psql "$DATABASE_URL" -f db/seed-inventory.sql
psql "$DATABASE_URL" -f db/seed-recipes.sql
psql "$DATABASE_URL" -f db/shared-cart.sql
psql "$DATABASE_URL" -f db/menu-images.sql
psql "$DATABASE_URL" -f db/migrations/001-customer-google-subject.sql
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f db/migrations/002-project2-order-history.sql
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f db/seed-order-history.sql
```

If the database already exists from an earlier Sprint, run the later scripts again:

```bash
psql "$DATABASE_URL" -f db/menu-images.sql
psql "$DATABASE_URL" -f db/shared-cart.sql
```

4. Put the same URL in Render as `DATABASE_URL` (and optionally in `local/db.txt` for laptop runs — see below).
5. For employee Google login:

```bash
psql "$DATABASE_URL" -f db/employee.sql
```

Update the seeded emails to real Google accounts (see `docs/google-oauth-setup.md`).

## Project 2 order history

`db/seed-order-history.sql` holds the Project 2 order history unchanged: 91,500 orders from
Sept 2, 2024 to Aug 31, 2025 and their 235,531 order items, all guest orders at store 1. Run
`db/migrations/002-project2-order-history.sql` first. It moves any orders saved while building
Project 3 (created in 2026) above the Project 2 id range, along with their order items,
payments, and shared cart links, and adds indexes on `order_item.order_id` and
`orders.created_at`. Both scripts are safe to run again. The manager **Sales** page shows this
history under **All history**, totaled by month. Loaded on the team's Neon database on
Dec 6, 2026.

## Local API without exporting DATABASE_URL

Create `local/db.txt` (gitignored):

```
url=jdbc:postgresql://YOUR-NEON-HOST/neondb?sslmode=require
user=YOUR_USER
password=YOUR_PASSWORD
```

## Manager inventory view

After manager sign-in, choose **View inventory** or open `/manager/inventory`.
The read-only screen calls `GET /api/manager/inventory` with the employee session
and reads `inventory_item` from the configured database on every load/refresh.
Only managers may call this endpoint; cashiers receive HTTP 403 and missing or
invalid sessions receive HTTP 401. No orders are created by this screen.

The menu seed does not populate inventory. An empty `inventory_item` table shows
**No inventory items found**. Load your actual inventory records (including their
referenced stores) to see stock quantities; no sample quantities are substituted.

To verify with a populated database:

1. Sign in as a manager and open **View inventory**. Compare quantities and units
   with `SELECT * FROM inventory_item ORDER BY store_id, name, id;`.
2. Change a quantity through your normal database workflow, then select
   **Refresh inventory** and confirm the updated value appears.
3. Confirm quantities at or below the reorder threshold show **Reorder**.
4. Sign in as a cashier and confirm `/manager/inventory` redirects to cashier home;
   calling the inventory API with a cashier token should return 403.
5. Confirm database failures show an error with a refresh option.
