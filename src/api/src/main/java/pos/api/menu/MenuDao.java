package pos.api.menu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import pos.api.db.Database;

/**
 * JDBC reads against menu_item. Same query shape as Project 2 MenuDao,
 * plus optional image_url for the customer menu.
 */
public class MenuDao {
   private static final String SELECT_COLUMNS =
      "SELECT id, name, category, base_price, is_available, "
      + "calorie, protein, fat, carbohydrates, allergens, image_url FROM menu_item";

   // Row 6 "Appetizer" in category "Category" is a Project 2 placeholder, not food anyone
   // can order, so the menu leaves that category out. Old orders that point at it still work.
   public List<MenuItem> loadAvailable() {
      return queryList(SELECT_COLUMNS
         + " WHERE is_available = TRUE AND category <> 'Category' ORDER BY category, name");
   }

   private List<MenuItem> queryList(String sql) {
      List<MenuItem> items = new ArrayList<MenuItem>();
      Connection conn = null;

      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(sql);
         ResultSet rows = stmt.executeQuery();
         while (rows.next()) {
            items.add(new MenuItem(
               rows.getInt("id"),
               rows.getString("name"),
               rows.getString("category"),
               rows.getDouble("base_price"),
               rows.getBoolean("is_available"),
               nullableInt(rows, "calorie"),
               nullableInt(rows, "protein"),
               nullableInt(rows, "fat"),
               nullableInt(rows, "carbohydrates"),
               rows.getString("allergens"),
               rows.getString("image_url")));
         }
         rows.close();
         stmt.close();
      } catch (Exception e) {
         throw new RuntimeException("Could not load menu items: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }

      return items;
   }

   // getInt() turns SQL NULL into 0, which would read as "0 calories"; keep null instead.
   private static Integer nullableInt(ResultSet rows, String column) throws java.sql.SQLException {
      int value = rows.getInt(column);
      return rows.wasNull() ? null : Integer.valueOf(value);
   }
}
