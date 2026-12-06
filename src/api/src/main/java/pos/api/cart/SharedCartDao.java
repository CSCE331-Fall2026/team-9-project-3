package pos.api.cart;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import pos.api.auth.Employee;
import pos.api.db.Database;
import pos.api.order.MealSelection;
import pos.api.order.OrderDao;
import pos.api.order.OrderLine;

public class SharedCartDao {
   private static final String CODE_LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
   private static final int CODE_LENGTH = 6;
   private static final String CART_COLUMNS =
      "SELECT id, join_code, host_email, host_name, status, created_at, order_id FROM shared_cart";

   private final Random random = new SecureRandom();
   private final OrderDao orders;

   public SharedCartDao(OrderDao orders) {
      this.orders = orders;
   }

   public SharedCart mine(Employee customer) throws Exception {
      try (Connection conn = Database.open()) {
         conn.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
         conn.setAutoCommit(false);
         return mine(conn, customer, false);
      }
   }

   private SharedCart mine(Connection conn, Employee customer, boolean openOnly) throws Exception {
      String condition = openOnly ? "status = 'open'" : "status IN ('open', 'placed')";
      try (var stmt = conn.prepareStatement(CART_COLUMNS
         + " WHERE LOWER(host_email) = LOWER(?) AND " + condition
         + " ORDER BY (status = 'open') DESC, id DESC LIMIT 1")) {
         stmt.setString(1, customer.getEmail());
         try (var rows = stmt.executeQuery()) {
            return rows.next() ? snapshot(conn, rows, customer) : null;
         }
      }
   }

   public SharedCart create(Employee customer) throws Exception {
      try (Connection conn = Database.open()) {
         conn.setAutoCommit(false);
         try (var lock = conn.createStatement()) {
            lock.execute("LOCK TABLE shared_cart IN SHARE ROW EXCLUSIVE MODE");
         }
         SharedCart existing = mine(conn, customer, true);
         if (existing != null) {
            return existing;
         }

         try (var stmt = conn.prepareStatement(
            "INSERT INTO shared_cart (join_code, host_email, host_name) VALUES (?, ?, LEFT(?, 100)) "
            + "ON CONFLICT (join_code) DO NOTHING RETURNING id, join_code, host_email, host_name, "
            + "status, created_at, order_id")) {
            for (int attempt = 0; attempt < 10; attempt++) {
               stmt.setString(1, newJoinCode(random));
               stmt.setString(2, customer.getEmail());
               stmt.setString(3, customer.getName());
               try (var rows = stmt.executeQuery()) {
                  if (rows.next()) {
                     SharedCart cart = snapshot(conn, rows, customer);
                     conn.commit();
                     return cart;
                  }
               }
            }
         }
      }
      throw new IllegalStateException("Could not allocate a shared cart code.");
   }

   public SharedCart view(String code, Employee customer) throws Exception {
      try (Connection conn = Database.open()) {
         conn.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
         conn.setAutoCommit(false);
         return byCode(conn, code, customer);
      }
   }

   public SharedCart addItem(String code, Employee customer, int menuItemId) throws Exception {
      return update(code, customer, (conn, cart) -> {
         orders.validateExtra(conn, menuItemId);
         try (var stmt = conn.prepareStatement(
            "INSERT INTO shared_cart_item (shared_cart_id, menu_item_id, added_by_email, added_by_name) "
            + "VALUES (?, ?, ?, LEFT(?, 100)) "
            + "ON CONFLICT (shared_cart_id, menu_item_id, LOWER(added_by_email)) "
            + "DO UPDATE SET quantity = shared_cart_item.quantity + 1")) {
            stmt.setInt(1, cart.id());
            stmt.setInt(2, menuItemId);
            stmt.setString(3, customer.getEmail());
            stmt.setString(4, customer.getName());
            stmt.executeUpdate();
         }
      });
   }

   public SharedCart addMeal(String code, Employee customer, MealSelection meal) throws Exception {
      return update(code, customer, (conn, cart) -> {
         orders.validateMeal(conn, meal);
         try (var stmt = conn.prepareStatement(
            "INSERT INTO shared_cart_meal (shared_cart_id, size_id, side_ids, entree_ids, "
            + "added_by_email, added_by_name) VALUES (?, ?, ?, ?, ?, LEFT(?, 100))")) {
            stmt.setInt(1, cart.id());
            stmt.setInt(2, meal.getSizeId());
            stmt.setArray(3, conn.createArrayOf("integer", meal.getSideIds().toArray()));
            stmt.setArray(4, conn.createArrayOf("integer", meal.getEntreeIds().toArray()));
            stmt.setString(5, customer.getEmail());
            stmt.setString(6, customer.getName());
            stmt.executeUpdate();
         }
      });
   }

   public SharedCart remove(String code, Employee customer, int lineId) throws Exception {
      return update(code, customer, (conn, cart) -> {
         if (lineId == 0 || lineId == Integer.MIN_VALUE) {
            throw new IllegalArgumentException("Choose a cart line to remove.");
         }
         String table = lineId < 0 ? "shared_cart_meal" : "shared_cart_item";
         try (var stmt = conn.prepareStatement("DELETE FROM " + table
            + " WHERE shared_cart_id = ? AND id = ? AND (? OR LOWER(added_by_email) = LOWER(?))")) {
            stmt.setInt(1, cart.id());
            stmt.setInt(2, Math.abs(lineId));
            stmt.setBoolean(3, cart.host());
            stmt.setString(4, customer.getEmail());
            if (stmt.executeUpdate() == 0) {
               throw new IllegalArgumentException("That line is no longer present or you cannot remove it.");
            }
         }
      });
   }

   public SharedCart checkout(String code, Employee customer) throws Exception {
      return transact(code, customer, (conn, cart) -> {
         if (!cart.host()) {
            throw new SecurityException("Only the host can place the shared order.");
         }
         if (cart.orderId() != null) {
            return;
         }
         if (customer.getGoogleSubject() == null) {
            throw new IllegalArgumentException("Sign out and sign in with Google again to place an order.");
         }

         List<OrderLine> extras = new ArrayList<>();
         List<MealSelection> meals = new ArrayList<>();
         try (var stmt = conn.prepareStatement(
            "SELECT menu_item_id, quantity FROM shared_cart_item WHERE shared_cart_id = ? ORDER BY id")) {
            stmt.setInt(1, cart.id());
            try (var rows = stmt.executeQuery()) {
               while (rows.next()) {
                  extras.add(new OrderLine(rows.getInt(1), rows.getInt(2)));
               }
            }
         }
         try (var stmt = conn.prepareStatement(
            "SELECT size_id, side_ids, entree_ids FROM shared_cart_meal WHERE shared_cart_id = ? ORDER BY id")) {
            stmt.setInt(1, cart.id());
            try (var rows = stmt.executeQuery()) {
               while (rows.next()) {
                  meals.add(new MealSelection(rows.getInt(1),
                     Arrays.asList((Integer[]) rows.getArray(2).getArray()),
                     Arrays.asList((Integer[]) rows.getArray(3).getArray())));
               }
            }
         }

         var order = orders.saveOrder(conn, extras, meals, customer);
         try (var stmt = conn.prepareStatement("UPDATE shared_cart SET status = 'placed', order_id = ? WHERE id = ?")) {
            stmt.setInt(1, order.getOrderId());
            stmt.setInt(2, cart.id());
            stmt.executeUpdate();
         }
      });
   }

   private SharedCart update(String code, Employee customer, CartChange change) throws Exception {
      return transact(code, customer, (conn, cart) -> {
         if (!"open".equals(cart.status())) {
            throw new IllegalArgumentException("This group order has already been placed.");
         }
         change.apply(conn, cart);
      });
   }

   // Serialize every edit with checkout. The cart row stays locked until the order and status commit.
   private SharedCart transact(String code, Employee customer, CartChange change) throws Exception {
      try (Connection conn = Database.open()) {
         conn.setAutoCommit(false);
         // Take the table lock needed for the checkout UPDATE before locking a row.
         try (var lock = conn.createStatement()) {
            lock.execute("LOCK TABLE shared_cart IN ROW EXCLUSIVE MODE");
         }
         try (var stmt = prepareByCode(conn, code, " FOR UPDATE");
              var rows = stmt.executeQuery()) {
            if (!rows.next()) {
               return null;
            }
            change.apply(conn, snapshot(conn, rows, customer));
         }
         SharedCart result = byCode(conn, code, customer);
         conn.commit();
         return result;
      }
   }

   private SharedCart byCode(Connection conn, String code, Employee customer) throws Exception {
      try (var stmt = prepareByCode(conn, code, ""); var rows = stmt.executeQuery()) {
         return rows.next() ? snapshot(conn, rows, customer) : null;
      }
   }

   private PreparedStatement prepareByCode(Connection conn, String code, String lock) throws Exception {
      var stmt = conn.prepareStatement(CART_COLUMNS + " WHERE join_code = ? AND status IN ('open', 'placed')" + lock);
      stmt.setString(1, code.trim().toUpperCase(Locale.ROOT));
      return stmt;
   }

   private SharedCart snapshot(Connection conn, ResultSet cart, Employee customer) throws Exception {
      int id = cart.getInt("id");
      boolean host = customer.getEmail().equalsIgnoreCase(cart.getString("host_email"));
      Integer orderId = cart.getObject("order_id", Integer.class);
      List<SharedCart.Line> items = List.of();
      double subtotal;
      if (orderId == null) {
         items = loadLines(conn, id, host, customer.getEmail());
         subtotal = items.stream().mapToDouble(SharedCart.Line::total).sum();
      } else {
         try (var stmt = conn.prepareStatement("SELECT total FROM orders WHERE id = ?")) {
            stmt.setInt(1, orderId);
            try (var rows = stmt.executeQuery()) {
               rows.next();
               subtotal = rows.getDouble(1);
            }
         }
      }
      return new SharedCart(id, cart.getString("join_code"), cart.getString("host_name"),
         cart.getString("status"), String.valueOf(cart.getTimestamp("created_at")), host,
         orderId, items, Math.round(subtotal * 100.0) / 100.0);
   }

   private List<SharedCart.Line> loadLines(Connection conn, int cartId, boolean host, String email)
      throws Exception {
      // Keep old Sprint 2 lines visible. Legacy loose entrees and unavailable items can be removed.
      String sql = """
         SELECT -meal.id AS line_id, size.name, choices.names, 1 AS quantity,
                size.base_price + choices.upcharges AS total, meal.added_by_email, meal.added_by_name,
                size.is_available AND choices.available AS orderable
         FROM shared_cart_meal meal JOIN menu_item size ON size.id = meal.size_id
         CROSS JOIN LATERAL (
            SELECT ARRAY_AGG(m.name ORDER BY choice.position) AS names,
                   COALESCE(SUM(m.base_price) FILTER (WHERE choice.position > CARDINALITY(meal.side_ids)), 0)
                     AS upcharges,
                   COALESCE(BOOL_AND(COALESCE(m.is_available, FALSE)), TRUE) AS available
            FROM UNNEST(meal.side_ids || meal.entree_ids) WITH ORDINALITY AS choice(id, position)
            LEFT JOIN menu_item m ON m.id = choice.id
         ) choices
         WHERE meal.shared_cart_id = ?
         UNION ALL
         SELECT i.id, m.name, ARRAY[]::varchar[], i.quantity, m.base_price * i.quantity,
                i.added_by_email, i.added_by_name, m.is_available AND m.category NOT IN ('Size', 'Entree')
         FROM shared_cart_item i JOIN menu_item m ON m.id = i.menu_item_id
         WHERE i.shared_cart_id = ?
         ORDER BY line_id
         """;
      List<SharedCart.Line> items = new ArrayList<>();
      try (var stmt = conn.prepareStatement(sql)) {
         stmt.setInt(1, cartId);
         stmt.setInt(2, cartId);
         try (var rows = stmt.executeQuery()) {
            while (rows.next()) {
               Object[] names = (Object[]) rows.getArray("names").getArray();
               List<String> choices = Arrays.stream(names)
                  .map(name -> name == null ? "Unavailable choice" : name.toString()).toList();
               items.add(new SharedCart.Line(rows.getInt("line_id"), rows.getString("name"),
                  choices, rows.getInt("quantity"), rows.getDouble("total"), rows.getString("added_by_name"),
                  host || email.equalsIgnoreCase(rows.getString("added_by_email")), rows.getBoolean("orderable")));
            }
         }
      }
      return items;
   }

   @FunctionalInterface
   private interface CartChange {
      void apply(Connection conn, SharedCart cart) throws Exception;
   }

   public static String newJoinCode(Random random) {
      StringBuilder code = new StringBuilder();
      for (int i = 0; i < CODE_LENGTH; i++) {
         code.append(CODE_LETTERS.charAt(random.nextInt(CODE_LETTERS.length())));
      }
      return code.toString();
   }
}
