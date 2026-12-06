-- Shared (group) carts for the novel feature (Sprint 2, issue #23).
-- A customer creates one and gets a short join code to give to friends.
-- Items in a shared cart (Sprint 2, issue #24) live in shared_cart_item, one row per menu item
-- per person, so the host and everyone who joins add to the same cart.
-- Safe to run more than once.

CREATE TABLE IF NOT EXISTS shared_cart (
  id SERIAL PRIMARY KEY,
  join_code VARCHAR(8) UNIQUE NOT NULL,
  host_email VARCHAR(100) NOT NULL,
  host_name VARCHAR(100),
  status VARCHAR(20) NOT NULL DEFAULT 'open',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  order_id INT UNIQUE REFERENCES orders (id)
);

-- Sprint 3 #37. Safe to re-run on a Sprint 2 database. The host story sets this
-- when the group order is placed; friends read it back on the cart.
ALTER TABLE shared_cart ADD COLUMN IF NOT EXISTS order_id INT UNIQUE REFERENCES orders (id);

CREATE TABLE IF NOT EXISTS shared_cart_item (
  id SERIAL PRIMARY KEY,
  shared_cart_id INT NOT NULL REFERENCES shared_cart (id),
  menu_item_id INT NOT NULL REFERENCES menu_item (id),
  added_by_email VARCHAR(100) NOT NULL,
  added_by_name VARCHAR(100),
  quantity INT NOT NULL DEFAULT 1 CHECK (quantity > 0),
  added_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS shared_cart_item_cart_idx ON shared_cart_item (shared_cart_id);

-- One line per person per menu item per cart. addItem relies on this: adding the same item
-- again adds 1 to quantity instead of making a second row, even if two taps arrive together.
CREATE UNIQUE INDEX IF NOT EXISTS shared_cart_item_one_per_person_idx
  ON shared_cart_item (shared_cart_id, menu_item_id, LOWER(added_by_email));

-- Meals in a shared cart (Sprint 3, issue #35). A meal is a size plus its sides and entrees, the
-- same shape as My cart. One person can add several meals, so a meal is its own row and is not
-- merged by item. shared_cart_item above still holds extras (apps, drinks, a side on its own).
CREATE TABLE IF NOT EXISTS shared_cart_meal (
  id SERIAL PRIMARY KEY,
  shared_cart_id INT NOT NULL REFERENCES shared_cart (id),
  size_item_id INT NOT NULL REFERENCES menu_item (id),
  added_by_email VARCHAR(100) NOT NULL,
  added_by_name VARCHAR(100),
  added_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS shared_cart_meal_cart_idx ON shared_cart_meal (shared_cart_id);

-- The sides and entrees inside one meal. Removing a meal removes its rows here too.
CREATE TABLE IF NOT EXISTS shared_cart_meal_item (
  id SERIAL PRIMARY KEY,
  meal_id INT NOT NULL REFERENCES shared_cart_meal (id) ON DELETE CASCADE,
  menu_item_id INT NOT NULL REFERENCES menu_item (id),
  slot VARCHAR(10) NOT NULL CHECK (slot IN ('side', 'entree'))
);

CREATE INDEX IF NOT EXISTS shared_cart_meal_item_meal_idx ON shared_cart_meal_item (meal_id);
