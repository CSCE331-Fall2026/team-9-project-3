package pos.api.auth;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import pos.api.db.Database;

/**
 * Reads the {@code employee} table, which lists the Google emails allowed to sign in as a
 * cashier or manager.
 */
public class EmployeeDao {
   /** Creates the DAO. It holds no state; each lookup opens its own connection. */
   public EmployeeDao() {
   }

   /**
    * Looks up an active employee by email. The match ignores case and surrounding spaces,
    * and rows with {@code is_active = FALSE} are skipped so a removed employee cannot sign in.
    *
    * @param email Google account email to look for; null or blank returns null without a query
    * @return the matching employee with id, email, name, and role, or null if there is none
    * @throws RuntimeException if the database cannot be reached or the query fails
    */
   public Employee findActiveByEmail(String email) {
      if (email == null || email.isBlank()) {
         return null;
      }

      Connection conn = null;
      try {
         conn = Database.open();
         PreparedStatement stmt = conn.prepareStatement(
            "SELECT id, email, name, role FROM employee "
            + "WHERE LOWER(email) = LOWER(?) AND is_active = TRUE");
         stmt.setString(1, email.trim());
         ResultSet rows = stmt.executeQuery();
         Employee found = null;
         if (rows.next()) {
            found = new Employee(
               rows.getInt("id"),
               rows.getString("email"),
               rows.getString("name"),
               rows.getString("role"));
         }
         rows.close();
         stmt.close();
         return found;
      } catch (Exception e) {
         throw new RuntimeException("Could not look up employee: " + e.getMessage(), e);
      } finally {
         Database.close(conn);
      }
   }
}
