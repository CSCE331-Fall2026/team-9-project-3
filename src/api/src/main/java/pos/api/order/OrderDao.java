package pos.api.order;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import pos.api.auth.Employee;
import pos.api.db.Database;

/**
 * JDBC writes for cashier and personal pickup orders. Same idea as Project 2 OrderDao.submitOrder:
 * the orders row and its order_item rows are saved together or not at all.
 */
public class OrderDao {
   /** Store every order is saved to; the app runs one store. */
   private static final int STORE_ID = 1;
   /** Order type for a cashier order; pickup orders use {@code "pickup"}. */
   private static final String ORDER_TYPE = "in-store";

   /** Status of a new cashier order. Payment is a later story, so a new order is saved as open and not paid yet. */
   private static final String STATUS_OPEN = "open";
   /** Payment status of every new order until payment is built. */
   private static final String PAYMENT_PENDING = "pending";

   /** Sides and entrees each meal size holds, as {sides, entrees}. Keep this in step with src/web/src/lib/ticket.js. */
   private static final Map<String, int[]> MEAL_SLOTS = new HashMap<String, int[]>();

   static {
      MEAL_SLOTS.put("Bowl", new int[] {1, 1});
      MEAL_SLOTS.put("Plate", new int[] {1, 2});
      MEAL_SLOTS.put("Bigger Plate", new int[] {1, 3});
      MEAL_SLOTS.put("Kids Meal", new int[] {1, 1});
      MEAL_SLOTS.put("A La Carte", new int[] {0, 1});
   }

   /** Creates the DAO. It keeps no connection; each call opens and closes its own. */
   public OrderDao() {
   }

   /**
    * Saves a cashier's in-store order. Prices come from {@code menu_item}, not the browser.
    * Meal sides are stored at $0 because the size price already includes them, premium entrees keep
    * their upcharge, and loose entrees and sizes are rejected. Inventory is reduced by each item's
    * recipe in the same transaction.
    *
    * @param extras items sold on their own (sides, appetizers, drinks), or null
    * @param meals meals with a size, sides, and entrees, or null
    * @return the new order id, subtotal, line count, and whether inventory changed
    * @throws IllegalArgumentException if the order is empty or a meal or item is not allowed
    * @throws RuntimeException if the database write fails; nothing is saved
    */
   public SavedOrder createOrder(List<OrderLine> extras, List<MealSelection> meals) {
      return createOrder(extras, meals, null);
   }

   /**
    * Saves a customer pickup order from My cart or a placed shared cart. Works like
    * {@link #createOrder(List, List)} but links the order to the customer's row (found or created by
    * Google subject) and saves it with type {@code pickup} and status {@code placed}.
    *
    * @param extras items sold on their own, or null
    * @param meals meals in the order, or null
    * @param customer signed-in customer; must carry a Google subject
    * @return the new order id, subtotal, line count, and whether inventory changed
    * @throws IllegalArgumentException if the order is empty, an item is not allowed, or the email
    *         already belongs to another Google account
    * @throws RuntimeException if the database write fails; nothing is saved
    */
   public SavedOrder createPickupOrder(List<OrderLine> extras, List<MealSelection> meals, Employee customer) {
      return createOrder(extras, meals, customer);
   }

   /**
    * Shared body of both public save methods. Prices every line, locks the tables while it picks
    * new ids, writes the order and its items, applies recipes, and commits; any failure rolls back.
    *
    * @param extras items sold on their own, or null
    * @param meals meals in the order, or null
    * @param customer the pickup customer, or null for an in-store order
    * @return the saved order summary
    * @throws IllegalArgumentException if the order is empty or not allowed
    * @throws RuntimeException if the database write fails
    */
   private SavedOrder createOrder(List<OrderLine> extras, List<MealSelection> meals, Employee customer) {
      boolean noExtras = extras == null || extras.isEmpty();
      boolean noMeals = meals == null || meals.isEmpty();
      if (noExtras && noMeals) {
         throw new IllegalArgumentException("The order has no items.");
      }

      Connection conn = null;
      try {
         conn = Database.open();
         conn.setAutoCommit(false);

         List<PricedLine> priced = new ArrayList<PricedLine>();
         if (meals != null) {
            for (MealSelection meal : meals) {
               priced.addAll(priceMeal(conn, meal));
            }
         }
         if (extras != null) {
            for (OrderLine extra : extras) {
               priced.add(priceExtra(conn, extra));
            }
         }

         double subtotal = 0.0;
         for (PricedLine line : priced) {
            subtotal = subtotal + line.unitPrice * line.quantity;
         }
         subtotal = Math.round(subtotal * 100.0) / 100.0;

         Integer customerId = customer == null ? null : findOrCreateCustomer(conn, customer);
         lockForIdAllocation(conn, "orders, order_item");
         int orderId = nextId(conn, "orders");
         insertOrder(conn, orderId, subtotal, customerId);
         insertOrderItems(conn, orderId, priced);
         int inventoryRows = applyRecipes(conn, priced);

         conn.commit();
         return new SavedOrder(orderId, subtotal, priced.size(), inventoryRows > 0);
      } catch (IllegalArgumentException e) {
         rollback(conn);
         throw e;
      } catch (Exception e) {
         rollback(conn);
         throw new RuntimeException("Could not save the order: " + e.getMessage(), e);
      } finally {
         restoreAutoCommit(conn);
         Database.close(conn);
      }
   }

   /**
    * Checks one meal against {@code MEAL_SLOTS} and turns it into priced lines: the size at its
    * price, each side at $0, and each entree at its own price (0 unless premium).
    *
    * @param conn open connection inside the order transaction
    * @param meal chosen size, sides, and entrees
    * @return the size line followed by its side and entree lines
    * @throws IllegalArgumentException if the size is not a meal size, the counts are wrong, or an id
    *         is in the wrong category
    * @throws Exception if a query fails
    */
   private List<PricedLine> priceMeal(Connection conn, MealSelection meal) throws Exception {
      SoldItem size = findItem(conn, meal.getSizeId());
      int[] slots = MEAL_SLOTS.get(size.name);
      if (!"Size".equals(size.category) || slots == null) {
         throw new IllegalArgumentException(size.name + " is not a meal size.");
      }
      if (meal.getSideIds().size() != slots[0] || meal.getEntreeIds().size() != slots[1]) {
         throw new IllegalArgumentException(size.name + " needs " + slots[0]
            + (slots[0] == 1 ? " side and " : " sides and ")
            + slots[1] + (slots[1] == 1 ? " entree." : " entrees."));
      }

      List<PricedLine> lines = new ArrayList<PricedLine>();
      lines.add(new PricedLine(size.id, 1, size.price));
      for (Integer sideId : meal.getSideIds()) {
         SoldItem side = findItem(conn, sideId.intValue());
         if (!"Side".equals(side.category)) {
            throw new IllegalArgumentException(side.name + " is not a side.");
         }
         lines.add(new PricedLine(side.id, 1, 0.0));
      }
      for (Integer entreeId : meal.getEntreeIds()) {
         SoldItem entree = findItem(conn, entreeId.intValue());
         if (!"Entree".equals(entree.category)) {
            throw new IllegalArgumentException(entree.name + " is not an entree.");
         }
         lines.add(new PricedLine(entree.id, 1, entree.price));
      }
      return lines;
   }

   /**
    * Prices an item sold on its own at its menu price times quantity.
    *
    * @param conn open connection inside the order transaction
    * @param extra item and quantity
    * @return the priced line
    * @throws IllegalArgumentException if the quantity is below 1 or the item is a size or entree
    * @throws Exception if the query fails
    */
   private PricedLine priceExtra(Connection conn, OrderLine extra) throws Exception {
      if (extra.getQuantity() < 1) {
         throw new IllegalArgumentException("Quantity must be at least 1.");
      }
      SoldItem item = findItem(conn, extra.getMenuItemId());
      if ("Entree".equals(item.category) || "Size".equals(item.category)) {
         throw new IllegalArgumentException(
            item.name + " has to be part of a meal. Choose a size first.");
      }
      return new PricedLine(item.id, extra.getQuantity(), item.price);
   }

   /**
    * Loads an available menu item's name, category, and price.
    *
    * @param conn open connection
    * @param menuItemId item to load
    * @return the item
    * @throws IllegalArgumentException if the item does not exist or is not available
    * @throws Exception if the query fails
    */
   private SoldItem findItem(Connection conn, int menuItemId) throws Exception {
      PreparedStatement stmt = conn.prepareStatement(
         "SELECT name, category, base_price FROM menu_item WHERE id = ? AND is_available = TRUE");
      stmt.setInt(1, menuItemId);
      ResultSet rows = stmt.executeQuery();

      if (!rows.next()) {
         rows.close();
         stmt.close();
         throw new IllegalArgumentException(
            "Menu item " + menuItemId + " does not exist or is not available.");
      }

      SoldItem item = new SoldItem(
         menuItemId,
         rows.getString("name"),
         rows.getString("category"),
         rows.getDouble("base_price"));
      rows.close();
      stmt.close();
      return item;
   }

   /**
    * Finds the {@code customer} row for a signed-in Google account, in three steps: a row already
    * linked to the Google subject; else a row with the same email and no subject, which gets the
    * subject attached; else a brand-new row.
    *
    * @param conn open connection inside the order transaction
    * @param customer signed-in customer with email, name, and Google subject
    * @return the customer id
    * @throws IllegalArgumentException if the email is already linked to a different Google account
    * @throws Exception if a statement fails
    */
   private int findOrCreateCustomer(Connection conn, Employee customer) throws Exception {
      lockForIdAllocation(conn, "customer");

      // 1. Already linked to this Google account.
      try (PreparedStatement stmt = conn.prepareStatement(
         "SELECT id FROM customer WHERE google_subject = ?")) {
         stmt.setString(1, customer.getGoogleSubject());
         try (ResultSet rows = stmt.executeQuery()) {
            if (rows.next()) {
               return rows.getInt("id");
            }
         }
      }

      // 2. Same email from an older row without a Google id — attach it.
      try (PreparedStatement stmt = conn.prepareStatement(
         "SELECT id, google_subject FROM customer WHERE LOWER(email) = LOWER(?)")) {
         stmt.setString(1, customer.getEmail());
         try (ResultSet rows = stmt.executeQuery()) {
            if (rows.next()) {
               int id = rows.getInt("id");
               String existingSubject = rows.getString("google_subject");
               if (existingSubject != null && !existingSubject.isBlank()
                  && !existingSubject.equals(customer.getGoogleSubject())) {
                  throw new IllegalArgumentException(
                     "This email already has a customer record. Contact the store for help.");
               }
               try (PreparedStatement update = conn.prepareStatement(
                  "UPDATE customer SET google_subject = ?, name = LEFT(?, 100) WHERE id = ?")) {
                  update.setString(1, customer.getGoogleSubject());
                  update.setString(2, customer.getName());
                  update.setInt(3, id);
                  update.executeUpdate();
               }
               return id;
            }
         }
      }

      // 3. Brand-new customer.
      try (PreparedStatement stmt = conn.prepareStatement(
         "INSERT INTO customer (id, name, email, google_subject) VALUES (?, LEFT(?, 100), ?, ?) "
         + "RETURNING id")) {
         stmt.setInt(1, nextId(conn, "customer"));
         stmt.setString(2, customer.getName());
         stmt.setString(3, customer.getEmail());
         stmt.setString(4, customer.getGoogleSubject());
         try (ResultSet rows = stmt.executeQuery()) {
            rows.next();
            return rows.getInt("id");
         }
      }
   }

   /**
    * Inserts the {@code orders} row. An in-store order is saved as type {@code in-store}, status
    * {@code open}; a pickup order as type {@code pickup}, status {@code placed}. Payment is pending in both.
    *
    * @param conn open connection inside the order transaction
    * @param orderId id picked by {@link #nextId}
    * @param subtotal total in dollars
    * @param customerId customer id, or null for an in-store order
    * @throws Exception if the insert fails
    */
   private void insertOrder(Connection conn, int orderId, double subtotal, Integer customerId) throws Exception {

      PreparedStatement stmt = conn.prepareStatement(
         "INSERT INTO orders "
         + "(id, customer_id, store_id, order_type, status, total, discount, payment_method) "
         + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
      stmt.setInt(1, orderId);

      stmt.setObject(2, customerId, Types.INTEGER);
      stmt.setInt(3, STORE_ID);
      stmt.setString(4, customerId == null ? ORDER_TYPE : "pickup");
      stmt.setString(5, customerId == null ? STATUS_OPEN : "placed");
      stmt.setDouble(6, subtotal);
      stmt.setDouble(7, 0.0);
      stmt.setString(8, PAYMENT_PENDING);
      stmt.executeUpdate();
      stmt.close();
   }

   /**
    * Inserts one {@code order_item} row per priced line, with ids following the current maximum.
    *
    * @param conn open connection inside the order transaction
    * @param orderId order the items belong to
    * @param lines priced lines in display order
    * @throws Exception if the batch insert fails
    */
   private void insertOrderItems(Connection conn, int orderId, List<PricedLine> lines)
      throws Exception {
      PreparedStatement stmt = conn.prepareStatement(
         "INSERT INTO order_item (id, order_id, menu_item_id, quantity, custom, unit_price) "
         + "VALUES (?, ?, ?, ?, ?, ?)");

      int itemId = nextId(conn, "order_item");
      for (PricedLine line : lines) {
         stmt.setInt(1, itemId);
         stmt.setInt(2, orderId);
         stmt.setInt(3, line.menuItemId);
         stmt.setInt(4, line.quantity);
         stmt.setNull(5, Types.VARCHAR);
         stmt.setDouble(6, line.unitPrice);
         stmt.addBatch();
         itemId = itemId + 1;
      }

      stmt.executeBatch();
      stmt.close();
   }

   /**
    * Subtracts each line's recipe from stock in the same transaction, so a saved order and its
    * inventory change succeed or fail together. Items with no recipe leave stock alone. The
    * subtraction uses the row's current quantity and never goes below 0, so two orders at once do
    * not overwrite each other.
    *
    * @param conn open connection inside the order transaction
    * @param lines priced lines whose recipes to apply
    * @return number of inventory rows changed
    * @throws Exception if an update fails
    */
   private int applyRecipes(Connection conn, List<PricedLine> lines) throws Exception {
      PreparedStatement stmt = conn.prepareStatement(
         "UPDATE inventory_item AS i "
         + "SET qty_on_hand = GREATEST(0, i.qty_on_hand - r.qty_used * ?) "
         + "FROM recipe_line AS r "
         + "WHERE r.inventory_id = i.id AND r.menu_item_id = ?");
      int touched = 0;
      for (PricedLine line : lines) {
         stmt.setDouble(1, line.quantity);
         stmt.setInt(2, line.menuItemId);
         touched = touched + stmt.executeUpdate();
      }
      stmt.close();
      return touched;
   }

   /** A menu item as read while pricing an order. */
   private static class SoldItem {
      /** Menu item id. */
      private final int id;
      /** Item name, used in error messages. */
      private final String name;
      /** Item category, used to check where it may go. */
      private final String category;
      /** Base price in dollars. */
      private final double price;

      /**
       * Creates the item.
       *
       * @param id menu item id
       * @param name item name, used in error messages
       * @param category item category, used to check where it may go
       * @param price base price in dollars
       */
      private SoldItem(int id, String name, String category, double price) {
         this.id = id;
         this.name = name;
         this.category = category;
         this.price = price;
      }
   }

   /**
    * One {@code order_item} row to write: item, quantity, and the unit price the server chose.
    */
   private static class PricedLine {
      /** Menu item sold. */
      private final int menuItemId;
      /** How many. */
      private final int quantity;
      /** Price per unit in dollars, chosen by the server. */
      private final double unitPrice;

      /**
       * Creates the line.
       *
       * @param menuItemId item sold
       * @param quantity how many
       * @param unitPrice price per unit in dollars
       */
      private PricedLine(int menuItemId, int quantity, double unitPrice) {
         this.menuItemId = menuItemId;
         this.quantity = quantity;
         this.unitPrice = unitPrice;
      }
   }

   /**
    * Locks tables in SHARE ROW EXCLUSIVE mode so two orders saved at once cannot pick the same
    * {@code MAX(id) + 1}. The lock ends when the transaction commits or rolls back.
    *
    * @param conn open connection inside the order transaction
    * @param tables comma-separated table names from this class, never browser input
    * @throws Exception if the lock fails
    */
   private void lockForIdAllocation(Connection conn, String tables) throws Exception {
      try (var stmt = conn.createStatement()) {
         stmt.execute("LOCK TABLE " + tables + " IN SHARE ROW EXCLUSIVE MODE");
      }
   }

   /**
    * Picks the next id as {@code MAX(id) + 1}, the same as Project 2, because our tables have no
    * sequences. The table name only ever comes from this class, never from the browser.
    *
    * @param conn open connection
    * @param table table to read
    * @return the next free id, or 1 for an empty table
    * @throws Exception if the query fails
    */
   private int nextId(Connection conn, String table) throws Exception {
      PreparedStatement stmt =
         conn.prepareStatement("SELECT COALESCE(MAX(id), 0) + 1 FROM " + table);
      ResultSet rows = stmt.executeQuery();
      rows.next();
      int id = rows.getInt(1);
      rows.close();
      stmt.close();
      return id;
   }

   /**
    * Rolls back the transaction and only logs a failure, so the original error is the one reported.
    *
    * @param conn connection to roll back; null is ignored
    */
   private void rollback(Connection conn) {
      if (conn == null) {
         return;
      }
      try {
         conn.rollback();
      } catch (Exception e) {
         System.out.println("Rollback failed: " + e.getMessage());
      }
   }

   /**
    * Turns auto-commit back on before the connection is closed.
    *
    * @param conn connection to reset; null is ignored
    */
   private void restoreAutoCommit(Connection conn) {
      if (conn == null) {
         return;
      }
      try {
         conn.setAutoCommit(true);
      } catch (Exception e) {
         System.out.println("Could not reset auto-commit: " + e.getMessage());
      }
   }
}
