package pos.api.order;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pos.api.db.Database;

/**
 * Read-only sales summary for the manager: order count and sales total for the last N days,
 * plus the most recent orders in that window.
 *
 * The window is measured with the database's own clock (LOCALTIMESTAMP), the same clock that
 * stamps orders.created_at. Neon runs in UTC, so this avoids "today" ending at 6 PM Texas time.
 */
public class SalesSummaryDao {
   /** Most recent orders listed under the totals. */
   private static final int RECENT_LIMIT = 10;

   /**
    * Order count and sales total since {@code days} days ago, by the database clock.
    * The window is bound twice; 0 days means every order, including the Project 2 history.
    */
   private static final String SUMMARY_SQL =
      "SELECT COUNT(*) AS order_count, COALESCE(SUM(total), 0) AS sales_total "
      + "FROM orders "
      + "WHERE (? = 0 OR created_at >= LOCALTIMESTAMP - (? * INTERVAL '1 day'))";

   /**
    * Order count and sales total per period in the window, oldest first. The first parameter is
    * the {@code to_char} format: one row per day, or per month for all order history.
    */
   private static final String DAILY_SQL =
      "SELECT to_char(created_at, ?) AS day, "
      + "COUNT(*) AS order_count, COALESCE(SUM(total), 0) AS sales_total "
      + "FROM orders "
      + "WHERE (? = 0 OR created_at >= LOCALTIMESTAMP - (? * INTERVAL '1 day')) "
      + "GROUP BY 1 "
      + "ORDER BY 1";

   /**
    * Newest orders in the window with minutes since each was placed. GREATEST(0, ...) so a small
    * clock difference can never show a negative "minutes ago".
    */
   private static final String RECENT_SQL =
      "SELECT id, order_type, status, total, "
      + "GREATEST(0, FLOOR(EXTRACT(EPOCH FROM (LOCALTIMESTAMP - created_at)) / 60)) "
      + "AS minutes_ago "
      + "FROM orders "
      + "WHERE (? = 0 OR created_at >= LOCALTIMESTAMP - (? * INTERVAL '1 day')) "
      + "ORDER BY created_at DESC, id DESC "
      + "LIMIT ?";

   /** Creates the DAO. It keeps no connection; each call opens and closes its own. */
   public SalesSummaryDao() {
   }

   /**
    * Builds the manager's sales summary for the last {@code days} days, or for all order
    * history when {@code days} is 0.
    *
    * @param days window length in days; {@code App} only allows 0 (all history), 1, 7, or 30
    * @return a map with {@code days}, {@code orderCount}, {@code salesTotal}, {@code averageOrder}
    *         (0 when there are no orders), {@code recentOrders} (up to 10, newest first), and
    *         {@code daily} (one entry per day that had orders, or per month for all history)
    * @throws Exception if the database cannot be reached or a query fails
    */
   public Map<String, Object> loadSummary(int days) throws Exception {
      Map<String, Object> summary = new LinkedHashMap<>();
      summary.put("days", days);

      try (Connection conn = Database.open()) {
         int orderCount = 0;
         double salesTotal = 0.0;
         try (PreparedStatement stmt = conn.prepareStatement(SUMMARY_SQL)) {
            stmt.setInt(1, days);
            stmt.setInt(2, days);
            try (ResultSet rows = stmt.executeQuery()) {
               rows.next();
               orderCount = rows.getInt("order_count");
               salesTotal = rows.getDouble("sales_total");
            }
         }

         double average = orderCount == 0 ? 0.0 : salesTotal / orderCount;
         summary.put("orderCount", orderCount);
         summary.put("salesTotal", roundToCents(salesTotal));
         summary.put("averageOrder", roundToCents(average));
         summary.put("recentOrders", loadRecent(conn, days));
         summary.put("daily", loadDaily(conn, days));
      }
      return summary;
   }

   /**
    * Totals orders per calendar day inside the window (per month for all history), for the
    * orders-by-day table.
    *
    * @param conn open connection
    * @param days window length in days
    * @return one map per period with {@code day} (YYYY-MM-DD, or YYYY-MM for all history),
    *         {@code orderCount}, and {@code salesTotal}, oldest first
    * @throws Exception if the query fails
    */
   private List<Map<String, Object>> loadDaily(Connection conn, int days) throws Exception {
      List<Map<String, Object>> daysInWindow = new ArrayList<>();
      try (PreparedStatement stmt = conn.prepareStatement(DAILY_SQL)) {
         stmt.setString(1, days == 0 ? "YYYY-MM" : "YYYY-MM-DD");
         stmt.setInt(2, days);
         stmt.setInt(3, days);
         try (ResultSet rows = stmt.executeQuery()) {
            while (rows.next()) {
               Map<String, Object> day = new LinkedHashMap<>();
               day.put("day", rows.getString("day"));
               day.put("orderCount", rows.getInt("order_count"));
               day.put("salesTotal", roundToCents(rows.getDouble("sales_total")));
               daysInWindow.add(day);
            }
         }
      }
      return daysInWindow;
   }

   /**
    * Loads the newest orders inside the window. Minutes ago is never negative, even if the clocks
    * differ slightly.
    *
    * @param conn open connection
    * @param days window length in days
    * @return up to 10 maps with {@code id}, {@code orderType}, {@code status}, {@code total}, and {@code minutesAgo}
    * @throws Exception if the query fails
    */
   private List<Map<String, Object>> loadRecent(Connection conn, int days) throws Exception {
      List<Map<String, Object>> orders = new ArrayList<>();
      try (PreparedStatement stmt = conn.prepareStatement(RECENT_SQL)) {
         stmt.setInt(1, days);
         stmt.setInt(2, days);
         stmt.setInt(3, RECENT_LIMIT);
         try (ResultSet rows = stmt.executeQuery()) {
            while (rows.next()) {
               Map<String, Object> order = new LinkedHashMap<>();
               order.put("id", rows.getInt("id"));
               order.put("orderType", rows.getString("order_type"));
               order.put("status", rows.getString("status"));
               order.put("total", roundToCents(rows.getDouble("total")));
               order.put("minutesAgo", rows.getInt("minutes_ago"));
               orders.add(order);
            }
         }
      }
      return orders;
   }

   /**
    * Rounds a dollar amount to cents. Totals are FLOAT in the schema, so this runs before they are sent to the screen.
    *
    * @param amount dollars
    * @return the amount rounded to 2 decimal places
    */
   private static double roundToCents(double amount) {
      return Math.round(amount * 100.0) / 100.0;
   }
}
