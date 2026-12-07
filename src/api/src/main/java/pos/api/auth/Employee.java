package pos.api.auth;

/**
 * The signed-in user carried by a session token. Despite the name it is used for every role:
 * a cashier or manager loaded from the {@code employee} table, or a customer built from a
 * Google sign-in (id 0, role {@code "customer"}). Instances are immutable.
 */
public class Employee {
   /** The Google account subject that identifies a customer across sign-ins. */
   private final int id;
   /** The Google account subject that identifies a customer across sign-ins. */
   private final String email;
   /** The Google account subject that identifies a customer across sign-ins. */
   private final String name;
   /** The Google account subject that identifies a customer across sign-ins. */
   private final String role;
   /** The Google account subject that identifies a customer across sign-ins. */
   private final String googleSubject;

   /**
    * Creates a user with no Google subject. Used for employees read from the database,
    * where the email alone decides the role.
    *
    * @param id employee row id, or 0 for a customer
    * @param email Google account email
    * @param name display name shown in the app bar
    * @param role {@code "cashier"}, {@code "manager"}, or {@code "customer"}
    */
   public Employee(int id, String email, String name, String role) {
      this(id, email, name, role, null);
   }

   /**
    * Creates a user that also carries the Google account subject. Customers need the subject
    * so pickup orders and shared carts can be tied to the same Google account later.
    *
    * @param id employee row id, or 0 for a customer
    * @param email Google account email
    * @param name display name shown in the app bar
    * @param role {@code "cashier"}, {@code "manager"}, or {@code "customer"}
    * @param googleSubject Google's stable account id ({@code sub} claim), or null if unknown
    */
   public Employee(int id, String email, String name, String role, String googleSubject) {
      this.id = id;
      this.email = email;
      this.name = name;
      this.role = role;
      this.googleSubject = googleSubject;
   }

   /**
    * Returns the Google account subject that identifies a customer across sign-ins.
    *
    * @return the {@code sub} claim from Google, or null for employees and old tokens
    */
   public String getGoogleSubject() {
      return googleSubject;
   }

   /**
    * Returns the database id of the employee row.
    *
    * @return the {@code employee.id} value, or 0 for a customer
    */
   public int getId() {
      return id;
   }

   /**
    * Returns the Google account email the user signed in with.
    *
    * @return email address as Google reported it
    */
   public String getEmail() {
      return email;
   }

   /**
    * Returns the name shown to the user and on tickets.
    *
    * @return display name, which falls back to the email when Google gives no name
    */
   public String getName() {
      return name;
   }

   /**
    * Returns the role that decides which routes and screens this user may open.
    *
    * @return {@code "cashier"}, {@code "manager"}, or {@code "customer"}
    */
   public String getRole() {
      return role;
   }
}
