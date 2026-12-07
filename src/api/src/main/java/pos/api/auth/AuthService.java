package pos.api.auth;

import java.util.HashMap;
import java.util.Map;

/**
 * Turns a Google sign-in into one of our session tokens and checks those tokens on later
 * requests. Employees must be listed in the {@code employee} table; any Google account can
 * sign in as a customer.
 */
public class AuthService {
   /** Checks Google ID tokens. */
   private final GoogleTokenVerifier googleTokenVerifier;
   /** Looks up which emails are employees. */
   private final EmployeeDao employeeDao;
   /** Signs and verifies session tokens. */
   private final SessionTokens sessionTokens;

   /**
    * Wires the service to its collaborators.
    *
    * @param googleTokenVerifier checks Google ID tokens against our OAuth client id
    * @param employeeDao looks up which emails are cashiers or managers
    * @param sessionTokens signs and verifies our own session tokens
    */
   public AuthService(
      GoogleTokenVerifier googleTokenVerifier,
      EmployeeDao employeeDao,
      SessionTokens sessionTokens) {
      this.googleTokenVerifier = googleTokenVerifier;
      this.employeeDao = employeeDao;
      this.sessionTokens = sessionTokens;
   }

   /**
    * Signs in a cashier or manager. Verifies the Google ID token, then requires the email to
    * be an active row in the {@code employee} table so a random Google account cannot reach
    * employee screens.
    *
    * @param idToken Google ID token (JWT) from the sign-in button
    * @return a map with {@code token} (our session token) and {@code user} (see {@link #userMap})
    * @throws AuthException if Google rejects the token or the email is not an employee
    * @throws Exception if Google cannot be reached
    */
   public Map<String, Object> loginWithGoogle(String idToken) throws Exception {
      GoogleTokenVerifier.GoogleIdentity identity = googleTokenVerifier.verify(idToken);
      Employee employee = employeeDao.findActiveByEmail(identity.getEmail());
      if (employee == null) {
         throw new AuthException(
            "This Google account is not linked to an employee role. Ask a manager to add "
            + identity.getEmail() + " to the employee list.");
      }

      String token = sessionTokens.issue(employee);
      Map<String, Object> body = new HashMap<String, Object>();
      body.put("token", token);
      body.put("user", userMap(employee));
      return body;
   }

   /**
    * Signs in a customer with any Google account. No database row is read here: the customer
    * row is found or created by Google subject when the first pickup order is placed.
    *
    * @param idToken Google ID token (JWT) from the customer sign-in button
    * @return a map with {@code token} and {@code user}; the user has role {@code "customer"}
    * @throws AuthException if Google rejects the token or returns no account id
    * @throws Exception if Google cannot be reached
    */
   public Map<String, Object> loginCustomerWithGoogle(String idToken) throws Exception {
      GoogleTokenVerifier.GoogleIdentity identity = googleTokenVerifier.verify(idToken);
      if (identity.getSubject() == null || identity.getSubject().isBlank()) {
         throw new AuthException("Google did not return an account ID.");
      }
      Employee customer = new Employee(0, identity.getEmail(), identity.getName(), "customer",
         identity.getSubject());
      Map<String, Object> body = new HashMap<>();
      body.put("token", sessionTokens.issue(customer));
      body.put("user", userMap(customer));
      return body;
   }

   /**
    * Checks the {@code Authorization} header and requires a cashier or manager role.
    *
    * @param authorizationHeader raw header value, with or without the {@code Bearer } prefix
    * @return the signed-in employee
    * @throws AuthException if the token is missing, invalid, expired, or belongs to a customer
    */
   public Employee requireEmployee(String authorizationHeader) throws AuthException {
      Employee user = requireUser(authorizationHeader);
      if (!"cashier".equalsIgnoreCase(user.getRole()) && !"manager".equalsIgnoreCase(user.getRole())) {
         throw new AuthException("Employee sign-in required.");
      }
      return user;
   }

   /**
    * Checks the {@code Authorization} header for any signed-in user, of any role. Strips an
    * optional {@code Bearer } prefix (any case) before verifying the token signature and expiry.
    *
    * @param authorizationHeader raw header value, with or without the {@code Bearer } prefix
    * @return the user stored in the token
    * @throws AuthException if the header is empty or the token is invalid or expired
    */
   public Employee requireUser(String authorizationHeader) throws AuthException {
      if (authorizationHeader == null || authorizationHeader.isBlank()) {
         throw new AuthException("Sign in required.");
      }
      String token = authorizationHeader.trim();
      if (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
         token = token.substring(7).trim();
      }
      return sessionTokens.verify(token);
   }

   /**
    * Builds the JSON user object the web app reads after sign-in and from {@code /api/auth/me}.
    *
    * @param employee the signed-in user
    * @return a map with {@code id}, {@code email}, {@code name}, {@code role}, and
    *         {@code canPlacePickup}, which is true only for a customer whose token has a Google subject
    */
   public static Map<String, Object> userMap(Employee employee) {
      Map<String, Object> user = new HashMap<String, Object>();
      user.put("id", employee.getId());
      user.put("email", employee.getEmail());
      user.put("name", employee.getName());
      user.put("role", employee.getRole());
      // Customers need a Google subject in the session to place pickup orders (#27).
      user.put("canPlacePickup",
         "customer".equalsIgnoreCase(employee.getRole()) && employee.getGoogleSubject() != null);
      return user;
   }
}
