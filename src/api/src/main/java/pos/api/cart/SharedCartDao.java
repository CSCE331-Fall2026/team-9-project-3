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
   public static final String STATUS_OPEN = "open";
   public static final String STATUS_CLOSED = "closed";
   public static final String STATUS_PLACED = "placed";

   // No 0/O or 1/I/L, so a code read out loud or typed from a phone is hard to get wrong.
   private static final String CODE_LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
   private static final int CODE_LENGTH = 6;
   private static final int MAX_CODE_TRIES = 10;

   // The kinds of item that can go in a shared cart without a meal.
   private static final List<String> SOLD_ALONE = Arrays.asList("Side", "Appetizer", "Drink");

   private static final String SELECT_COLUMNS =
      "SELECT sc.id, sc.join_code, sc.host_email, sc.host_name, sc.status, sc.created_at, "
      + "sc.order_id, o.total AS order_total "
      + "FROM shared_cart sc LEFT JOIN orders o ON o.id = sc.order_id";

   private final Random random = new SecureRandom();

   /**
    * Closes every open shared cart this customer hosts. The host does this on purpose.
    * Sign-out does not call it. Creating a fresh cart still closes the previous open one.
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
    * The open shared cart this customer is hosting, or null if they have none.
    * The host's page uses this after a refresh to find their cart again.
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
    * The open shared cart with this join code, or null if there is none (wrong or closed code).
    * Codes are matched ignoring case and spaces, so "k7qm4p " finds "K7QM4P".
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
    * Open cart, or one whose group order was already placed. Closed and unknown codes are null.
    * Friends keep polling this after the host places the order. Adding items still uses
    * {@link #findOpenByCode}.
    */
   public SharedCart findVisibleByCode(String joinCode) {
      if (joinCode == null) {
         return null;
      }
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            SELECT_COLUMNS + " WHERE sc.join_code = ? AND sc.status IN (?, ?)");
         stmt.setString(1, joinCode.trim().toUpperCase());
         stmt.setString(2, STATUS_OPEN);
         stmt.setString(3, STATUS_PLACED);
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
    * Adds a menu item to a cart. Adding the same item again by the same person bumps the
    * quantity instead of making a second line. Returns false if the item is not on the menu
    * or is not available. Throws IllegalArgumentException (with a message for the customer) for
    * a size, an entree, or anything else that cannot be added on its own.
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
    * Adds one meal (a size plus its side and entrees) to a cart and returns the new meal id.
    * The meal is checked against MealRules and every item must be on the menu and available.
    * The meal and its items are saved together, so a refused meal leaves nothing behind.
    * Throws IllegalArgumentException with a message for the customer if the meal is not allowed.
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

   private void addMealItem(PreparedStatement insertItem, int mealId, int menuItemId, String slot)
      throws Exception {
      insertItem.setInt(1, mealId);
      insertItem.setInt(2, menuItemId);
      insertItem.setString(3, slot);
      insertItem.executeUpdate();
   }

   // An item that is on the menu and available, or an IllegalArgumentException.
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

   private static final class MenuRow {
      final String name;
      final String category;

      MenuRow(String name, String category) {
         this.name = name;
         this.category = category;
      }
   }

   /**
    * Removes a meal from a cart, but only if this person added it. Its sides and entrees go
    * with it. Returns false if there is no such meal in this cart or it is someone else's.
    */
   public boolean removeMeal(int cartId, int mealId, String email) {
      return deleteOwnLine("shared_cart_meal", cartId, mealId, email);
   }

   /**
    * Removes a whole extra line (an app, a drink, a side on its own) from a cart, but only if
    * this person added it. Returns false if there is no such line or it is someone else's.
    */
   public boolean removeItem(int cartId, int itemId, String email) {
      return deleteOwnLine("shared_cart_item", cartId, itemId, email);
   }

   // table is one of the two fixed names above, never user input.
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
    * Every meal in a cart, oldest first, with its sides and entrees and its price.
    * The price is the size price plus any premium entree upcharge (MealRules.price).
    */
   public List<SharedCartMeal> loadMeals(int cartId) {
      List<SharedCartMeal> meals = new ArrayList<SharedCartMeal>();
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "SELECT m.id, m.added_by_email, m.added_by_name, s.name AS size_name, "
            + "s.base_price AS size_price FROM shared_cart_meal m "
            + "JOIN menu_item s ON s.id = m.size_item_id "
            + "WHERE m.shared_cart_id = ? ORDER BY m.id");
         stmt.setInt(1, cartId);
         ResultSet rows = stmt.executeQuery();
         List<MealHead> heads = new ArrayList<MealHead>();
         while (rows.next()) {
            heads.add(new MealHead(rows.getInt("id"), rows.getString("size_name"),
               rows.getDouble("size_price"), rows.getString("added_by_email"),
               rows.getString("added_by_name")));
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

   private static final class MealHead {
      final int id;
      final String sizeName;
      final double sizePrice;
      final String email;
      final String name;

      MealHead(int id, String sizeName, double sizePrice, String email, String name) {
         this.id = id;
         this.sizeName = sizeName;
         this.sizePrice = sizePrice;
         this.email = email;
         this.name = name;
      }
   }

   // One meal's sides and entrees, then its price.
   private SharedCartMeal loadMeal(Connection conn, MealHead head) throws Exception {
      PreparedStatement stmt = conn.prepareStatement(
         "SELECT i.slot, x.name, x.base_price FROM shared_cart_meal_item i "
         + "JOIN menu_item x ON x.id = i.menu_item_id WHERE i.meal_id = ? ORDER BY i.id");
      stmt.setInt(1, head.id);
      ResultSet rows = stmt.executeQuery();
      List<String> sides = new ArrayList<String>();
      List<String> entrees = new ArrayList<String>();
      List<Double> entreePrices = new ArrayList<Double>();
      while (rows.next()) {
         if ("side".equals(rows.getString("slot"))) {
            sides.add(rows.getString("name"));
         } else {
            entrees.add(rows.getString("name"));
            entreePrices.add(Double.valueOf(rows.getDouble("base_price")));
         }
      }
      rows.close();
      stmt.close();
      return new SharedCartMeal(head.id, head.sizeName, sides, entrees,
         MealRules.price(head.sizePrice, entreePrices), head.email, head.name);
   }

   /**
    * The running subtotal before tax: every meal's price plus quantity times price for each
    * extra item. Rounded to cents so a long cart does not drift.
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
    * Every line in a cart, oldest first, with the item's name and current price.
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
    * Takes the open cart so a second tap cannot start another order.
    * Returns false when it is no longer open.
    */
   public boolean beginCheckout(int cartId) {
      return setStatus(cartId, STATUS_OPEN, "placing");
   }

   /** Attaches the pickup order and stops new items. Friends still load this cart. */
   public void markPlaced(int cartId, int orderId) {
      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "UPDATE shared_cart SET status = ?, order_id = ? WHERE id = ? AND status = ?");
         stmt.setString(1, STATUS_PLACED);
         stmt.setInt(2, orderId);
         stmt.setInt(3, cartId);
         stmt.setString(4, "placing");
         stmt.executeUpdate();
         stmt.close();
      } catch (Exception e) {
         throw new RuntimeException("Could not save the group order on the cart: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }

   /** Puts the cart back to open when saving the order failed. */
   public void reopenCheckout(int cartId) {
      setStatus(cartId, "placing", STATUS_OPEN);
   }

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

   /** Meals in this cart, in the shape the personal pickup order already prices. */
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

   /** Extra lines (apps, drinks, a side on its own) for the pickup order. */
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
    * A random code like "K7QM4P". Static so it can be checked without a database.
    */
   public static String newJoinCode(Random random) {
      StringBuilder code = new StringBuilder();
      for (int i = 0; i < CODE_LENGTH; i++) {
         code.append(CODE_LETTERS.charAt(random.nextInt(CODE_LETTERS.length())));
      }
      return code.toString();
   }

   // Picks codes until one is free. With 31^6 (about 887 million) codes a repeat is very rare.
   // join_code is also UNIQUE in the table, so two carts can never end up sharing one.
   private String unusedJoinCode(Connection conn) throws Exception {
      for (int i = 0; i < MAX_CODE_TRIES; i++) {
         String code = newJoinCode(random);
         if (!codeExists(conn, code)) {
            return code;
         }
      }
      throw new Exception("Could not find a free join code. Please try again.");
   }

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
