package pos.api.menu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import pos.api.db.Database;

/**
 * JDBC reads against {@code menu_item}. Same query shape as the Project 2 MenuDao,
 * plus the optional {@code image_url} for the customer menu pictures.
 */
public class MenuDao {
   /** Columns every menu query reads. */
   private static final String SELECT_COLUMNS =
      "SELECT id, name, category, base_price, is_available, "
      + "calorie, protein, fat, carbohydrates, allergens, image_url FROM menu_item";

   /** Creates the DAO. It keeps no connection; each call opens and closes its own. */
   public MenuDao() {
   }

   /**
    * Loads every item that is for sale, sorted by category then name. Row 6 "Appetizer" in
    * category "Category" is a Project 2 placeholder, not food anyone can order, so that
    * category is left out. Old orders that point at it still work.
    *
    * @return available menu items, possibly empty
    * @throws RuntimeException if the database query fails
    */
   public List<MenuItem> loadAvailable() {
      return queryList(SELECT_COLUMNS
         + " WHERE is_available = TRUE AND category <> 'Category' ORDER BY category, name");
   }

   /**
    * Runs a menu query and maps each row to a {@link MenuItem}.
    *
    * @param sql a fixed SELECT built from {@code SELECT_COLUMNS}; never browser input
    * @return the mapped rows in query order
    * @throws RuntimeException if the connection or query fails
    */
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

   /**
    * Reads a nullable integer column. {@code getInt()} turns SQL NULL into 0, which would read
    * as "0 calories", so this keeps null instead.
    *
    * @param rows result set positioned on a row
    * @param column column name
    * @return the value, or null if the column is SQL NULL
    * @throws java.sql.SQLException if the column does not exist
    */
   private static Integer nullableInt(ResultSet rows, String column) throws java.sql.SQLException {
      int value = rows.getInt(column);
      return rows.wasNull() ? null : Integer.valueOf(value);
   }
}
