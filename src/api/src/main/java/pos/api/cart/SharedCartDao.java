package pos.api.cart;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import pos.api.db.Database;
import pos.api.order.MealSelection;
import pos.api.order.OrderLine;

/**
 * JDBC reads and writes for shared_cart. Creating a cart does not submit an order.
 * The host places one later, and that writes a single pickup order.
 */
public class SharedCartDao {
   /** Status of a cart that friends can still add to. */
   public static final String STATUS_OPEN = "open";
   /** Status of a cart the host closed without placing it. */
   public static final String STATUS_CLOSED = "closed";
   /** Status of a cart while the host's checkout is saving the order; no new items are taken. */
   public static final String STATUS_PLACING = "placing";
   /** Status of a cart that became a pickup order. */
   public static final String STATUS_PLACED = "placed";

   /**
    * Letters a join code is drawn from. No 0/O or 1/I/L, so a code read out loud or typed from a
    * phone is hard to get wrong.
    */
   private static final String CODE_LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
   /** Characters in a join code. */
   private static final int CODE_LENGTH = 6;
   /** How many random codes to try before giving up. */
   private static final int MAX_CODE_TRIES = 10;

   /** The kinds of item that can go in a shared cart without a meal. */
   private static final List<String> SOLD_ALONE = Arrays.asList("Side", "Appetizer", "Drink");

   /** Cart columns plus the placed order's total, used by every cart lookup. */
   private static final String SELECT_COLUMNS =
      "SELECT sc.id, sc.join_code, sc.host_email, sc.host_name, sc.status, sc.created_at, "
      + "sc.order_id, o.total AS order_total "
      + "FROM shared_cart sc LEFT JOIN orders o ON o.id = sc.order_id";

   /** Secure random source for join codes, so codes cannot be guessed from earlier ones. */
   private final Random random = new SecureRandom();

   /** Creates the DAO. It keeps no connection; each call opens and closes its own. */
   public SharedCartDao() {
   }

   /**
    * Closes every open shared cart this customer hosts. The host does this on purpose.
    * Sign-out does not call it. Creating a fresh cart still closes the previous open one.
    *
    * @param hostEmail host's email, matched ignoring case
    * @throws RuntimeException if the update fails
    */
   public void closeOpenByHost(String hostEmail) {
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "UPDATE shared_cart SET status = ? WHERE LOWER(host_email) = LOWER(?) AND status = ?");
         stmt.setString(1, STATUS_CLOSED);
         stmt.setString(2, hostEmail);
         stmt.setString(3, STATUS_OPEN);
         stmt.executeUpdate();
         stmt.close();
      } catch (Exception e) {
         throw new RuntimeException("Could not close your shared cart: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Finds the open shared cart this customer is hosting. The host's page uses this after a
    * refresh to find their cart again.
    *
    * @param hostEmail host's email, matched ignoring case
    * @return the newest open cart for that host, or null if they have none
    * @throws RuntimeException if the query fails
    */
   public SharedCart findOpenByHost(String hostEmail) {
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            SELECT_COLUMNS + " WHERE LOWER(sc.host_email) = LOWER(?) AND sc.status = ? "
            + "ORDER BY id DESC LIMIT 1");
         stmt.setString(1, hostEmail);
         stmt.setString(2, STATUS_OPEN);
         ResultSet rows = stmt.executeQuery();

         SharedCart found = null;
         if (rows.next()) {
            found = readRow(rows);
         }
         rows.close();
         stmt.close();
         return found;
      } catch (Exception e) {
         throw new RuntimeException("Could not look up your shared cart: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Finds the open shared cart with this join code. Codes are matched ignoring case and
    * surrounding spaces, so "k7qm4p " finds "K7QM4P".
    *
    * @param joinCode code typed by a friend; null returns null
    * @return the open cart, or null for a wrong, closed, or placed code
    * @throws RuntimeException if the query fails
    */
   public SharedCart findOpenByCode(String joinCode) {
      if (joinCode == null) {
         return null;
      }
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            SELECT_COLUMNS + " WHERE sc.join_code = ? AND sc.status = ?");
         stmt.setString(1, joinCode.trim().toUpperCase());
         stmt.setString(2, STATUS_OPEN);
         ResultSet rows = stmt.executeQuery();

         SharedCart found = null;
         if (rows.next()) {
            found = readRow(rows);
         }
         rows.close();
         stmt.close();
         return found;
      } catch (Exception e) {
         throw new RuntimeException("Could not look up that join code: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Finds a cart that is open, being placed, or whose group order was already placed. Friends
    * keep polling this while and after the host places the order, so a poll that lands during
    * checkout still finds the cart and they see the confirmation. Adding items still uses
    * {@link #findOpenByCode}.
    *
    * @param joinCode join code; null returns null
    * @return the cart, or null for closed and unknown codes
    * @throws RuntimeException if the query fails
    */
   public SharedCart findVisibleByCode(String joinCode) {
      if (joinCode == null) {
         return null;
      }
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            SELECT_COLUMNS + " WHERE sc.join_code = ? AND sc.status IN (?, ?, ?)");
         stmt.setString(1, joinCode.trim().toUpperCase());
         stmt.setString(2, STATUS_OPEN);
         stmt.setString(3, STATUS_PLACING);
         stmt.setString(4, STATUS_PLACED);
         ResultSet rows = stmt.executeQuery();

         SharedCart found = null;
         if (rows.next()) {
            found = readRow(rows);
         }
         rows.close();
         stmt.close();
         return found;
      } catch (Exception e) {
         throw new RuntimeException("Could not look up that join code: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Adds a side, appetizer, or drink to a cart. Adding the same item again by the same person
    * bumps the quantity instead of making a second line; a unique index makes this safe when two
    * taps arrive at once.
    *
    * @param cartId cart to add to
    * @param menuItemId item to add
    * @param email email of the person adding it
    * @param name name shown next to the line
    * @return true if the line was added or its quantity went up; false if the item is not on the
    *         menu or not available
    * @throws IllegalArgumentException with a message for the customer for a size, an entree,
    *         or any other item that cannot be added on its own
    * @throws RuntimeException if the database write fails
    */
   public boolean addItem(int cartId, int menuItemId, String email, String name) {
      Connection conn = null;
      try {
         conn = Database.open();

         // 1. Only items that are on the menu and available can be added, and only the kinds that
         // are sold on their own. Sizes and entrees belong in a meal (addMeal). The placeholder
         // row in category "Category" is not a real item.
         PreparedStatement check = conn.prepareStatement(
            "SELECT name, category FROM menu_item WHERE id = ? AND is_available = TRUE");
         check.setInt(1, menuItemId);
         ResultSet found = check.executeQuery();
         MenuRow item = found.next()
            ? new MenuRow(found.getString("name"), found.getString("category")) : null;
         found.close();
         check.close();
         if (item == null) {
            return false;
         }
         if ("Size".equals(item.category) || "Entree".equals(item.category)) {
            throw new IllegalArgumentException(
               item.name + " has to be part of a meal. Choose a size first.");
         }
         if (!SOLD_ALONE.contains(item.category)) {
            throw new IllegalArgumentException(item.name + " cannot be added on its own.");
         }

         // 2. Add a new line, or add 1 to the quantity if this person already added this item.
         // The unique index on (cart, item, person) makes this safe even if two taps arrive
         // at the same moment.
         PreparedStatement insert = conn.prepareStatement(
            "INSERT INTO shared_cart_item (shared_cart_id, menu_item_id, added_by_email, "
            + "added_by_name) VALUES (?, ?, ?, ?) "
            + "ON CONFLICT (shared_cart_id, menu_item_id, LOWER(added_by_email)) "
            + "DO UPDATE SET quantity = shared_cart_item.quantity + 1");
         insert.setInt(1, cartId);
         insert.setInt(2, menuItemId);
         insert.setString(3, email);
         insert.setString(4, name);
         insert.executeUpdate();
         insert.close();
         return true;
      } catch (IllegalArgumentException e) {
         throw e;
      } catch (Exception e) {
         throw new RuntimeException("Could not add that item: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Adds one meal (a size plus its side and entrees) to a cart. The meal is checked with
    * {@link MealRules} and every item must be on the menu and available. The meal and its items are
    * saved in one transaction, so a refused meal leaves nothing behind.
    *
    * @param cartId cart to add to
    * @param meal chosen size, sides, and entrees
    * @param email email of the person adding it
    * @param name name shown next to the meal
    * @return the new {@code shared_cart_meal.id}
    * @throws IllegalArgumentException with a message for the customer if the meal is not allowed
    * @throws RuntimeException if the database write fails
    */
   public int addMeal(int cartId, MealSelection meal, String email, String name) {
      Connection conn = null;
      try {
         conn = Database.open();
         conn.setAutoCommit(false);
         try {
            int mealId = saveMeal(conn, cartId, meal, email, name);
            conn.commit();
            return mealId;
         } catch (Exception e) {
            conn.rollback();
            throw e;
         }
      } catch (IllegalArgumentException e) {
         throw e;
      } catch (Exception e) {
         throw new RuntimeException("Could not add that meal: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Validates a meal and inserts it and its side and entree rows on an open transaction.
    *
    * @param conn connection with auto-commit off; the caller commits or rolls back
    * @param cartId cart to add to
    * @param meal chosen size, sides, and entrees
    * @param email email of the person adding it
    * @param name name of the person adding it
    * @return the new meal id
    * @throws IllegalArgumentException if the size, a side, or an entree is wrong or unavailable
    * @throws Exception if a statement fails
    */
   private int saveMeal(Connection conn, int cartId, MealSelection meal, String email, String name)
      throws Exception {
      MenuRow size = findAvailable(conn, meal.getSizeId());
      MealRules.check(size.name, size.category,
         meal.getSideIds().size(), meal.getEntreeIds().size());

      for (Integer sideId : meal.getSideIds()) {
         MenuRow side = findAvailable(conn, sideId.intValue());
         if (!"Side".equals(side.category)) {
            throw new IllegalArgumentException(side.name + " is not a side.");
         }
      }
      for (Integer entreeId : meal.getEntreeIds()) {
         MenuRow entree = findAvailable(conn, entreeId.intValue());
         if (!"Entree".equals(entree.category)) {
            throw new IllegalArgumentException(entree.name + " is not an entree.");
         }
      }

      PreparedStatement insertMeal = conn.prepareStatement(
         "INSERT INTO shared_cart_meal (shared_cart_id, size_item_id, added_by_email, "
         + "added_by_name) VALUES (?, ?, ?, ?) RETURNING id");
      insertMeal.setInt(1, cartId);
      insertMeal.setInt(2, meal.getSizeId());
      insertMeal.setString(3, email);
      insertMeal.setString(4, name);
      ResultSet created = insertMeal.executeQuery();
      created.next();
      int mealId = created.getInt(1);
      created.close();
      insertMeal.close();

      PreparedStatement insertItem = conn.prepareStatement(
         "INSERT INTO shared_cart_meal_item (meal_id, menu_item_id, slot) VALUES (?, ?, ?)");
      for (Integer sideId : meal.getSideIds()) {
         addMealItem(insertItem, mealId, sideId.intValue(), "side");
      }
      for (Integer entreeId : meal.getEntreeIds()) {
         addMealItem(insertItem, mealId, entreeId.intValue(), "entree");
      }
      insertItem.close();
      return mealId;
   }

   /**
    * Inserts one side or entree row for a meal using a prepared insert.
    *
    * @param insertItem prepared {@code shared_cart_meal_item} insert
    * @param mealId meal the item belongs to
    * @param menuItemId side or entree id
    * @param slot {@code "side"} or {@code "entree"}
    * @throws Exception if the insert fails
    */
   private void addMealItem(PreparedStatement insertItem, int mealId, int menuItemId, String slot)
      throws Exception {
      insertItem.setInt(1, mealId);
      insertItem.setInt(2, menuItemId);
      insertItem.setString(3, slot);
      insertItem.executeUpdate();
   }

   /**
    * Loads the name and category of an item that is on the menu and available.
    *
    * @param conn open connection
    * @param menuItemId item to look up
    * @return the item's name and category
    * @throws IllegalArgumentException if the item does not exist or is not available
    * @throws Exception if the query fails
    */
   private MenuRow findAvailable(Connection conn, int menuItemId) throws Exception {
      PreparedStatement stmt = conn.prepareStatement(
         "SELECT name, category FROM menu_item WHERE id = ? AND is_available = TRUE");
      stmt.setInt(1, menuItemId);
      ResultSet rows = stmt.executeQuery();
      if (!rows.next()) {
         rows.close();
         stmt.close();
         throw new IllegalArgumentException(
            "Menu item " + menuItemId + " does not exist or is not available.");
      }
      MenuRow found = new MenuRow(rows.getString("name"), rows.getString("category"));
      rows.close();
      stmt.close();
      return found;
   }

   /** Name and category of a menu item, used while checking what can go in a cart. */
   private static final class MenuRow {
      /** Menu item name. */
      final String name;
      /** Menu item category. */
      final String category;

      /**
       * Creates the row.
       *
       * @param name menu item name
       * @param category menu item category
       */
      MenuRow(String name, String category) {
         this.name = name;
         this.category = category;
      }
   }

   /**
    * Removes a meal from a cart, but only if this person added it. Its sides and entrees go
    * with it through the foreign key cascade.
    *
    * @param cartId cart the meal is in
    * @param mealId meal to remove
    * @param email email of the person asking; must match who added the meal
    * @return true if a meal was removed; false if there is no such meal in this cart or it is
    *         someone else's
    * @throws RuntimeException if the delete fails
    */
   public boolean removeMeal(int cartId, int mealId, String email) {
      return deleteOwnLine("shared_cart_meal", cartId, mealId, email);
   }

   /**
    * Removes a whole extra line (an appetizer, a drink, a side on its own) from a cart, but only
    * if this person added it.
    *
    * @param cartId cart the line is in
    * @param itemId line to remove
    * @param email email of the person asking; must match who added the line
    * @return true if a line was removed; false if there is no such line or it is someone else's
    * @throws RuntimeException if the delete fails
    */
   public boolean removeItem(int cartId, int itemId, String email) {
      return deleteOwnLine("shared_cart_item", cartId, itemId, email);
   }

   /**
    * Sets the quantity on an extra line this person added.
    *
    * @param cartId cart the line is in
    * @param itemId line to change
    * @param email email of the person asking; must match who added the line
    * @param quantity new quantity, from 1 to 99
    * @return true if the line was updated; false when the line is missing or someone else added it
    * @throws IllegalArgumentException if the quantity is outside 1 to 99
    * @throws RuntimeException if the update fails
    */
   public boolean setItemQuantity(int cartId, int itemId, String email, int quantity) {
      if (quantity < 1 || quantity > 99) {
         throw new IllegalArgumentException("Quantity has to be from 1 to 99.");
      }
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "UPDATE shared_cart_item SET quantity = ? WHERE id = ? AND shared_cart_id = ? "
            + "AND LOWER(added_by_email) = LOWER(?)");
         stmt.setInt(1, quantity);
         stmt.setInt(2, itemId);
         stmt.setInt(3, cartId);
         stmt.setString(4, email);
         int updated = stmt.executeUpdate();
         stmt.close();
         return updated > 0;
      } catch (Exception e) {
         throw new RuntimeException("Could not update that quantity: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Replaces the size, side, and entrees of a meal this person added. The new meal is checked
    * the same way as a new one, and the swap happens in one transaction, so a refused meal leaves
    * the old one in place.
    *
    * @param cartId cart the meal is in
    * @param mealId meal to change
    * @param meal new size, sides, and entrees
    * @param email email of the person asking; must match who added the meal
    * @return true if the meal was replaced; false when the meal is missing or someone else added it
    * @throws IllegalArgumentException with a message for the customer if the new meal is not allowed
    * @throws RuntimeException if the database write fails
    */
   public boolean replaceMeal(int cartId, int mealId, MealSelection meal, String email) {
      Connection conn = null;
      try {
         conn = Database.open();
         conn.setAutoCommit(false);
         try {
            PreparedStatement own = conn.prepareStatement(
               "SELECT id FROM shared_cart_meal WHERE id = ? AND shared_cart_id = ? "
               + "AND LOWER(added_by_email) = LOWER(?)");
            own.setInt(1, mealId);
            own.setInt(2, cartId);
            own.setString(3, email);
            ResultSet rows = own.executeQuery();
            boolean found = rows.next();
            rows.close();
            own.close();
            if (!found) {
               conn.rollback();
               return false;
            }

            MenuRow size = findAvailable(conn, meal.getSizeId());
            MealRules.check(size.name, size.category,
               meal.getSideIds().size(), meal.getEntreeIds().size());
            for (Integer sideId : meal.getSideIds()) {
               MenuRow side = findAvailable(conn, sideId.intValue());
               if (!"Side".equals(side.category)) {
                  throw new IllegalArgumentException(side.name + " is not a side.");
               }
            }
            for (Integer entreeId : meal.getEntreeIds()) {
               MenuRow entree = findAvailable(conn, entreeId.intValue());
               if (!"Entree".equals(entree.category)) {
                  throw new IllegalArgumentException(entree.name + " is not an entree.");
               }
            }

            PreparedStatement clear = conn.prepareStatement(
               "DELETE FROM shared_cart_meal_item WHERE meal_id = ?");
            clear.setInt(1, mealId);
            clear.executeUpdate();
            clear.close();

            PreparedStatement update = conn.prepareStatement(
               "UPDATE shared_cart_meal SET size_item_id = ? WHERE id = ?");
            update.setInt(1, meal.getSizeId());
            update.setInt(2, mealId);
            update.executeUpdate();
            update.close();

            PreparedStatement insertItem = conn.prepareStatement(
               "INSERT INTO shared_cart_meal_item (meal_id, menu_item_id, slot) VALUES (?, ?, ?)");
            for (Integer sideId : meal.getSideIds()) {
               addMealItem(insertItem, mealId, sideId.intValue(), "side");
            }
            for (Integer entreeId : meal.getEntreeIds()) {
               addMealItem(insertItem, mealId, entreeId.intValue(), "entree");
            }
            insertItem.close();
            conn.commit();
            return true;
         } catch (Exception e) {
            conn.rollback();
            throw e;
         }
      } catch (IllegalArgumentException e) {
         throw e;
      } catch (Exception e) {
         throw new RuntimeException("Could not update that meal: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Deletes one line from a cart table if the given person added it.
    *
    * @param table {@code "shared_cart_meal"} or {@code "shared_cart_item"}; always a fixed name from
    *        this class, never user input
    * @param cartId cart the line is in
    * @param lineId row id to delete
    * @param email email that must match {@code added_by_email}
    * @return true if a row was deleted
    * @throws RuntimeException if the delete fails
    */
   private boolean deleteOwnLine(String table, int cartId, int lineId, String email) {
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "DELETE FROM " + table + " WHERE id = ? AND shared_cart_id = ? "
            + "AND LOWER(added_by_email) = LOWER(?)");
         stmt.setInt(1, lineId);
         stmt.setInt(2, cartId);
         stmt.setString(3, email);
         int removed = stmt.executeUpdate();
         stmt.close();
         return removed > 0;
      } catch (Exception e) {
         throw new RuntimeException("Could not remove that line: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Loads every meal in a cart, oldest first, with its sides and entrees and its price.
    * The price is the size price plus any premium entree upcharge ({@link MealRules#price}).
    *
    * @param cartId cart to read
    * @return the meals, possibly empty
    * @throws RuntimeException if a query fails
    */
   public List<SharedCartMeal> loadMeals(int cartId) {
      List<SharedCartMeal> meals = new ArrayList<SharedCartMeal>();
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "SELECT m.id, m.size_item_id, m.added_by_email, m.added_by_name, s.name AS size_name, "
            + "s.base_price AS size_price FROM shared_cart_meal m "
            + "JOIN menu_item s ON s.id = m.size_item_id "
            + "WHERE m.shared_cart_id = ? ORDER BY m.id");
         stmt.setInt(1, cartId);
         ResultSet rows = stmt.executeQuery();
         List<MealHead> heads = new ArrayList<MealHead>();
         while (rows.next()) {
            heads.add(new MealHead(rows.getInt("id"), rows.getInt("size_item_id"),
               rows.getString("size_name"), rows.getDouble("size_price"),
               rows.getString("added_by_email"), rows.getString("added_by_name")));
         }
         rows.close();
         stmt.close();

         for (MealHead head : heads) {
            meals.add(loadMeal(conn, head));
         }
         return meals;
      } catch (Exception e) {
         throw new RuntimeException("Could not load the cart meals: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /** The size and owner of one meal, read before its sides and entrees are loaded. */
   private static final class MealHead {
      /** Meal id. */
      final int id;
      /** Size menu item id. */
      final int sizeId;
      /** Size name. */
      final String sizeName;
      /** Size base price. */
      final double sizePrice;
      /** Email of the person who added the meal. */
      final String email;
      /** Name of the person who added the meal. */
      final String name;

      /**
       * Creates the head row.
       *
       * @param id meal id
       * @param sizeId size menu item id
       * @param sizeName size name
       * @param sizePrice size base price
       * @param email email of the person who added the meal
       * @param name name of the person who added the meal
       */
      MealHead(int id, int sizeId, String sizeName, double sizePrice, String email, String name) {
         this.id = id;
         this.sizeId = sizeId;
         this.sizeName = sizeName;
         this.sizePrice = sizePrice;
         this.email = email;
         this.name = name;
      }
   }

   /**
    * Loads one meal's sides and entrees, then works out its price.
    *
    * @param conn open connection
    * @param head the meal's size and owner
    * @return the full meal
    * @throws Exception if the query fails
    */
   private SharedCartMeal loadMeal(Connection conn, MealHead head) throws Exception {
      PreparedStatement stmt = conn.prepareStatement(
         "SELECT i.slot, i.menu_item_id, x.name, x.base_price FROM shared_cart_meal_item i "
         + "JOIN menu_item x ON x.id = i.menu_item_id WHERE i.meal_id = ? ORDER BY i.id");
      stmt.setInt(1, head.id);
      ResultSet rows = stmt.executeQuery();
      List<String> sides = new ArrayList<String>();
      List<Integer> sideIds = new ArrayList<Integer>();
      List<String> entrees = new ArrayList<String>();
      List<Integer> entreeIds = new ArrayList<Integer>();
      List<Double> entreePrices = new ArrayList<Double>();
      while (rows.next()) {
         if ("side".equals(rows.getString("slot"))) {
            sides.add(rows.getString("name"));
            sideIds.add(Integer.valueOf(rows.getInt("menu_item_id")));
         } else {
            entrees.add(rows.getString("name"));
            entreeIds.add(Integer.valueOf(rows.getInt("menu_item_id")));
            entreePrices.add(Double.valueOf(rows.getDouble("base_price")));
         }
      }
      rows.close();
      stmt.close();
      return new SharedCartMeal(head.id, head.sizeId, head.sizeName, sides, sideIds, entrees,
         entreeIds, MealRules.price(head.sizePrice, entreePrices), head.email, head.name);
   }

   /**
    * Works out the running subtotal before tax: every meal's price plus quantity times price for
    * each extra line. Rounded to cents so a long cart does not drift.
    *
    * @param items extra lines in the cart
    * @param meals meals in the cart
    * @return subtotal in dollars, rounded to cents
    */
   public static double subtotal(List<SharedCartItem> items, List<SharedCartMeal> meals) {
      double total = 0;
      for (SharedCartItem item : items) {
         total += item.getPrice() * item.getQuantity();
      }
      for (SharedCartMeal meal : meals) {
         total += meal.getPrice();
      }
      return Math.round(total * 100) / 100.0;
   }

   /**
    * Loads every extra line in a cart, oldest first, with the item's name and current price.
    *
    * @param cartId cart to read
    * @return the lines, possibly empty
    * @throws RuntimeException if the query fails
    */
   public List<SharedCartItem> loadItems(int cartId) {
      List<SharedCartItem> items = new ArrayList<SharedCartItem>();
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "SELECT i.id, i.menu_item_id, m.name, m.base_price, i.quantity, "
            + "i.added_by_email, i.added_by_name "
            + "FROM shared_cart_item i JOIN menu_item m ON m.id = i.menu_item_id "
            + "WHERE i.shared_cart_id = ? ORDER BY i.id");
         stmt.setInt(1, cartId);
         ResultSet rows = stmt.executeQuery();
         while (rows.next()) {
            items.add(new SharedCartItem(
               rows.getInt("id"),
               rows.getInt("menu_item_id"),
               rows.getString("name"),
               rows.getDouble("base_price"),
               rows.getInt("quantity"),
               rows.getString("added_by_email"),
               rows.getString("added_by_name")));
         }
         rows.close();
         stmt.close();
         return items;
      } catch (Exception e) {
         throw new RuntimeException("Could not load the cart items: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Creates a new open shared cart with a join code no other cart is using.
    *
    * @param hostEmail email of the customer creating it
    * @param hostName name shown to friends
    * @return the new cart, including its join code
    * @throws RuntimeException if no free code is found or the insert fails
    */
   public SharedCart create(String hostEmail, String hostName) {
      Connection conn = null;
      try {
         conn = Database.open();
         String code = unusedJoinCode(conn);

         PreparedStatement stmt = conn.prepareStatement(
            "INSERT INTO shared_cart (join_code, host_email, host_name, status) "
            + "VALUES (?, ?, ?, ?) "
            + "RETURNING id, join_code, host_email, host_name, status, created_at, order_id, "
            + "NULL::float8 AS order_total");
         stmt.setString(1, code);
         stmt.setString(2, hostEmail);
         stmt.setString(3, hostName);
         stmt.setString(4, STATUS_OPEN);
         ResultSet rows = stmt.executeQuery();
         rows.next();
         SharedCart cart = readRow(rows);
         rows.close();
         stmt.close();
         return cart;
      } catch (Exception e) {
         throw new RuntimeException("Could not create the shared cart: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Moves the cart from open to placing, so a second tap cannot start another order and
    * friends cannot add while it is being placed.
    *
    * @param cartId cart to place
    * @return true if this call took the cart; false when it is no longer open
    */
   public boolean beginCheckout(int cartId) {
      return setStatus(cartId, STATUS_OPEN, STATUS_PLACING);
   }

   /**
    * Records the pickup order on the cart and sets it to placed. Friends still load this cart
    * and see the order number.
    *
    * @param cartId cart that was placed
    * @param orderId pickup order that was saved
    * @throws RuntimeException if the update fails
    */
   public void markPlaced(int cartId, int orderId) {
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "UPDATE shared_cart SET status = ?, order_id = ? WHERE id = ? AND status = ?");
         stmt.setString(1, STATUS_PLACED);
         stmt.setInt(2, orderId);
         stmt.setInt(3, cartId);
         stmt.setString(4, STATUS_PLACING);
         stmt.executeUpdate();
         stmt.close();
      } catch (Exception e) {
         throw new RuntimeException("Could not save the group order on the cart: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Puts the cart back to open when saving the order failed, so the host can try again.
    *
    * @param cartId cart whose checkout failed
    */
   public void reopenCheckout(int cartId) {
      setStatus(cartId, STATUS_PLACING, STATUS_OPEN);
   }

   /**
    * Changes a cart's status only if it is currently in the expected state.
    *
    * @param cartId cart to change
    * @param from status the cart must have now
    * @param to new status
    * @return true if the row changed
    * @throws RuntimeException if the update fails
    */
   private boolean setStatus(int cartId, String from, String to) {
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "UPDATE shared_cart SET status = ? WHERE id = ? AND status = ?");
         stmt.setString(1, to);
         stmt.setInt(2, cartId);
         stmt.setString(3, from);
         int updated = stmt.executeUpdate();
         stmt.close();
         return updated > 0;
      } catch (Exception e) {
         throw new RuntimeException("Could not update the shared cart: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Loads the meals in a cart as size, side, and entree ids, the shape {@code OrderDao}
    * already prices for a personal pickup order.
    *
    * @param cartId cart being placed
    * @return one selection per meal, oldest first
    * @throws RuntimeException if a query fails
    */
   public List<MealSelection> loadMealSelections(int cartId) {
      List<MealSelection> meals = new ArrayList<MealSelection>();
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement mealsStmt = conn.prepareStatement(
            "SELECT id, size_item_id FROM shared_cart_meal WHERE shared_cart_id = ? ORDER BY id");
         mealsStmt.setInt(1, cartId);
         ResultSet mealRows = mealsStmt.executeQuery();
         while (mealRows.next()) {
            int mealId = mealRows.getInt("id");
            List<Integer> sides = new ArrayList<Integer>();
            List<Integer> entrees = new ArrayList<Integer>();
            PreparedStatement itemsStmt = conn.prepareStatement(
               "SELECT menu_item_id, slot FROM shared_cart_meal_item WHERE meal_id = ? ORDER BY id");
            itemsStmt.setInt(1, mealId);
            ResultSet itemRows = itemsStmt.executeQuery();
            while (itemRows.next()) {
               if ("side".equals(itemRows.getString("slot"))) {
                  sides.add(Integer.valueOf(itemRows.getInt("menu_item_id")));
               } else {
                  entrees.add(Integer.valueOf(itemRows.getInt("menu_item_id")));
               }
            }
            itemRows.close();
            itemsStmt.close();
            meals.add(new MealSelection(mealRows.getInt("size_item_id"), sides, entrees));
         }
         mealRows.close();
         mealsStmt.close();
         return meals;
      } catch (Exception e) {
         throw new RuntimeException("Could not load shared cart meals: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Loads the extra lines (appetizers, drinks, a side on its own) as order lines for the
    * pickup order.
    *
    * @param cartId cart being placed
    * @return one line per extra with its quantity, oldest first
    * @throws RuntimeException if the query fails
    */
   public List<OrderLine> loadExtraLines(int cartId) {
      List<OrderLine> lines = new ArrayList<OrderLine>();
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "SELECT menu_item_id, quantity FROM shared_cart_item WHERE shared_cart_id = ? ORDER BY id");
         stmt.setInt(1, cartId);
         ResultSet rows = stmt.executeQuery();
         while (rows.next()) {
            lines.add(new OrderLine(rows.getInt("menu_item_id"), rows.getInt("quantity")));
         }
         rows.close();
         stmt.close();
         return lines;
      } catch (Exception e) {
         throw new RuntimeException("Could not load shared cart items: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * Makes a random 6 character code like "K7QM4P". The alphabet leaves out 0, O, 1, I, and L
    * so a code read out loud or typed on a phone is hard to get wrong. Static so it can be tested
    * without a database.
    *
    * @param random source of randomness ({@link SecureRandom} in production)
    * @return a new code; it may already be in use, see {@code unusedJoinCode}
    */
   public static String newJoinCode(Random random) {
      StringBuilder code = new StringBuilder();
      for (int i = 0; i < CODE_LENGTH; i++) {
         code.append(CODE_LETTERS.charAt(random.nextInt(CODE_LETTERS.length())));
      }
      return code.toString();
   }

   /**
    * Picks codes until one is free. With 31^6 (about 887 million) codes a repeat is very rare,
    * and {@code join_code} is UNIQUE in the table, so two carts can never share one.
    *
    * @param conn open connection
    * @return a code no cart uses
    * @throws Exception if 10 tries all hit used codes
    */
   private String unusedJoinCode(Connection conn) throws Exception {
      for (int i = 0; i < MAX_CODE_TRIES; i++) {
         String code = newJoinCode(random);
         if (!codeExists(conn, code)) {
            return code;
         }
      }
      throw new Exception("Could not find a free join code. Please try again.");
   }

   /**
    * Checks whether any cart, in any status, already uses a code.
    *
    * @param conn open connection
    * @param code code to check
    * @return true if the code is taken
    * @throws Exception if the query fails
    */
   private boolean codeExists(Connection conn, String code) throws Exception {
      PreparedStatement stmt =
         conn.prepareStatement("SELECT 1 FROM shared_cart WHERE join_code = ?");
      stmt.setString(1, code);
      ResultSet rows = stmt.executeQuery();
      boolean exists = rows.next();
      rows.close();
      stmt.close();
      return exists;
   }

   /**
    * Maps the current row of a {@code SELECT_COLUMNS} query to a {@link SharedCart}.
    *
    * @param rows result set positioned on a row
    * @return the cart
    * @throws Exception if a column is missing
    */
   private SharedCart readRow(ResultSet rows) throws Exception {
      Object orderId = rows.getObject("order_id");
      Object orderTotal = rows.getObject("order_total");
      return new SharedCart(
         rows.getInt("id"),
         rows.getString("join_code"),
         rows.getString("host_email"),
         rows.getString("host_name"),
         rows.getString("status"),
         String.valueOf(rows.getTimestamp("created_at")),
         orderId == null ? null : ((Number) orderId).intValue(),
         orderTotal == null ? null : ((Number) orderTotal).doubleValue());
   }
}
