package pos.api.order;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pos.api.cart.SharedCartDao;
import pos.api.cart.SharedCartItem;
import pos.api.cart.SharedCartMeal;
import pos.api.db.Database;

/**
 * Read-only pickup tickets for the cashier. A placed shared cart is one group ticket, and
 * its lines come from the same cart rows the customers saw, so each line keeps the name of
 * the person who added it. A personal pickup order is its own ticket.
 */
public class TicketDao {
   private static final int TICKET_LIMIT = 20;

   // Pickup orders, newest first. shared_cart.order_id is set when the host places the cart,
   // so a matching cart row means this order is a group order.
   private static final String TICKETS_SQL =
      "SELECT o.id, o.total, o.status, c.name AS customer_name, "
      + "sc.id AS cart_id, sc.join_code, sc.host_name, "
      + "GREATEST(0, FLOOR(EXTRACT(EPOCH FROM (LOCALTIMESTAMP - o.created_at)) / 60)) "
      + "AS minutes_ago "
      + "FROM orders o "
      + "LEFT JOIN customer c ON c.id = o.customer_id "
      + "LEFT JOIN shared_cart sc ON sc.order_id = o.id "
      + "WHERE o.order_type = 'pickup' "
      + "ORDER BY o.created_at DESC, o.id DESC "
      + "LIMIT ?";

   private static final String ORDER_LINES_SQL =
      "SELECT m.name, m.category, oi.quantity, oi.unit_price "
      + "FROM order_item oi JOIN menu_item m ON m.id = oi.menu_item_id "
      + "WHERE oi.order_id = ? ORDER BY oi.id";

   private final SharedCartDao sharedCartDao;

   public TicketDao(SharedCartDao sharedCartDao) {
      this.sharedCartDao = sharedCartDao;
   }

   public List<Map<String, Object>> loadTickets() throws Exception {
      List<Map<String, Object>> tickets = new ArrayList<>();
      try (Connection conn = Database.open();
           PreparedStatement stmt = conn.prepareStatement(TICKETS_SQL)) {
         stmt.setInt(1, TICKET_LIMIT);
         try (ResultSet rows = stmt.executeQuery()) {
            while (rows.next()) {
               tickets.add(readTicket(conn, rows));
            }
         }
      }
      return tickets;
   }

   private Map<String, Object> readTicket(Connection conn, ResultSet rows) throws Exception {
      int orderId = rows.getInt("id");
      Object cartId = rows.getObject("cart_id");
      boolean group = cartId != null;

      Map<String, Object> ticket = new LinkedHashMap<>();
      ticket.put("orderId", orderId);
      ticket.put("group", group);
      ticket.put("status", rows.getString("status"));
      ticket.put("minutesAgo", rows.getInt("minutes_ago"));

      // The saved order total. This is the subtotal the host and friends were shown.
      ticket.put("subtotal", roundToCents(rows.getDouble("total")));

      if (group) {
         ticket.put("customerName", rows.getString("host_name"));
         ticket.put("joinCode", rows.getString("join_code"));
         ticket.put("lines", groupLines(((Number) cartId).intValue()));
      } else {
         String customerName = rows.getString("customer_name");
         ticket.put("customerName", customerName);
         ticket.put("joinCode", null);
         ticket.put("lines", personalLines(conn, orderId, customerName));
      }
      return ticket;
   }

   // One line per meal and per extra in the shared cart, each with who added it.
   private List<Map<String, Object>> groupLines(int cartId) {
      List<Map<String, Object>> lines = new ArrayList<>();
      for (SharedCartMeal meal : sharedCartDao.loadMeals(cartId)) {
         List<String> parts = new ArrayList<>(meal.getSideNames());
         parts.addAll(meal.getEntreeNames());
         lines.add(line(meal.getSizeName(), String.join(", ", parts), 1, meal.getPrice(),
            personName(meal.getAddedByName(), meal.getAddedByEmail())));
      }
      for (SharedCartItem item : sharedCartDao.loadItems(cartId)) {
         lines.add(line(item.getName(), "", item.getQuantity(),
            item.getPrice() * item.getQuantity(),
            personName(item.getAddedByName(), item.getAddedByEmail())));
      }
      return lines;
   }

   // A personal order has one customer, so every line was added by them.
   // order_item stores a meal as its size row followed by its sides and entrees. Those parts
   // are folded back into one meal line, the same way the group ticket shows a meal.
   private List<Map<String, Object>> personalLines(Connection conn, int orderId,
      String customerName) throws Exception {
      List<Map<String, Object>> lines = new ArrayList<>();
      Map<String, Object> meal = null;
      List<String> mealParts = new ArrayList<>();

      try (PreparedStatement stmt = conn.prepareStatement(ORDER_LINES_SQL)) {
         stmt.setInt(1, orderId);
         try (ResultSet rows = stmt.executeQuery()) {
            while (rows.next()) {
               String name = rows.getString("name");
               String category = rows.getString("category");
               int quantity = rows.getInt("quantity");
               double price = rows.getDouble("unit_price") * quantity;

               if ("Size".equals(category)) {
                  meal = line(name, "", quantity, price, customerName);
                  mealParts = new ArrayList<>();
                  lines.add(meal);
               } else if (meal != null && isMealPart(category, price)) {
                  // A side inside a meal is $0 and an entree only adds its upcharge.
                  mealParts.add(name);
                  meal.put("detail", String.join(", ", mealParts));
                  meal.put("price", roundToCents((Double) meal.get("price") + price));
               } else {
                  lines.add(line(name, "", quantity, price, customerName));
               }
            }
         }
      }
      return lines;
   }

   // Entrees are only sold inside a meal. A side bought on its own has a price, so it stays
   // its own line instead of being folded into the meal before it.
   private static boolean isMealPart(String category, double price) {
      return "Entree".equals(category) || ("Side".equals(category) && price == 0.0);
   }

   private static Map<String, Object> line(String name, String detail, int quantity,
      double price, String addedBy) {
      Map<String, Object> line = new LinkedHashMap<>();
      line.put("name", name);
      line.put("detail", detail);
      line.put("quantity", quantity);
      line.put("price", roundToCents(price));
      line.put("addedBy", addedBy);
      return line;
   }

   // Show the name when there is one, otherwise the email, the same as the shared cart does.
   private static String personName(String name, String email) {
      if (name != null && !name.isBlank()) {
         return name;
      }
      return email;
   }

   // Totals are FLOAT in the schema, so round before sending them to the screen.
   private static double roundToCents(double amount) {
      return Math.round(amount * 100.0) / 100.0;
   }
}
