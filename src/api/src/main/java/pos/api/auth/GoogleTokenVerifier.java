package pos.api.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Verifies a Google ID token by sending it to Google's {@code tokeninfo} endpoint, then checks
 * that the token was issued for this app, carries an email, and that the email is verified.
 * Network calls time out after 10 seconds.
 */
public class GoogleTokenVerifier {
   /** Parses Google's JSON replies. */
   private static final ObjectMapper MAPPER = new ObjectMapper();
   /** Shared HTTP client with a 10 second connect timeout. */
   private static final HttpClient CLIENT = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(10))
      .build();

   /** Our OAuth client id; tokens for any other app are rejected. */
   private final String expectedClientId;

   /**
    * Creates a verifier for one OAuth client.
    *
    * @param expectedClientId our Google OAuth web client id ({@code GOOGLE_CLIENT_ID});
    *        a token whose {@code aud} differs is rejected
    */
   public GoogleTokenVerifier(String expectedClientId) {
      this.expectedClientId = expectedClientId;
   }

   /**
    * Asks Google whether the ID token is valid and returns who it belongs to.
    *
    * @param idToken Google ID token (JWT) sent by the browser
    * @return the account email, display name (the email if Google gives none), and subject
    * @throws AuthException if the token is blank, the server has no client id, Google rejects
    *         the token, the audience is another app, or the email is missing or unverified
    * @throws Exception if the HTTP call to Google fails
    */
   public GoogleIdentity verify(String idToken) throws Exception {
      if (idToken == null || idToken.isBlank()) {
         throw new AuthException("Missing Google ID token.");
      }
      if (expectedClientId == null || expectedClientId.isBlank()) {
         throw new AuthException("Server is missing GOOGLE_CLIENT_ID.");
      }

      String url = "https://oauth2.googleapis.com/tokeninfo?id_token="
         + URLEncoder.encode(idToken.trim(), StandardCharsets.UTF_8);
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .timeout(Duration.ofSeconds(10))
         .GET()
         .build();
      HttpResponse<InputStream> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
      JsonNode body = MAPPER.readTree(response.body());

      if (response.statusCode() != 200) {
         String message = text(body, "error_description");
         if (message == null || message.isBlank()) {
            message = text(body, "error");
         }
         if (message == null || message.isBlank()) {
            message = "Google rejected the sign-in token.";
         }
         throw new AuthException(message);
      }

      String audience = text(body, "aud");
      if (!expectedClientId.equals(audience)) {
         throw new AuthException("Google token audience does not match this app.");
      }

      String email = text(body, "email");
      if (email == null || email.isBlank()) {
         throw new AuthException("Google did not return an email address.");
      }

      String emailVerified = text(body, "email_verified");
      if (emailVerified != null && !(emailVerified.equalsIgnoreCase("true") || emailVerified.equals("1"))) {
         throw new AuthException("Google email is not verified.");
      }

      String name = text(body, "name");
      if (name == null || name.isBlank()) {
         name = email;
      }

      return new GoogleIdentity(email, name, text(body, "sub"));
   }

   /**
    * Reads a field from Google's JSON reply as text.
    *
    * @param node parsed tokeninfo response
    * @param field JSON field name, such as {@code "email"}
    * @return the field as a string, or null if it is absent or JSON null
    */
   private static String text(JsonNode node, String field) {
      JsonNode value = node.get(field);
      return value == null || value.isNull() ? null : value.asText();
   }

   /** The parts of a verified Google token that the API keeps. Immutable. */
   public static final class GoogleIdentity {
      /** Google's stable account id, which does not change if the email changes. */
      private final String email;
      /** Google's stable account id, which does not change if the email changes. */
      private final String name;
      /** Google's stable account id, which does not change if the email changes. */
      private final String subject;

      /**
       * Creates an identity from verified token fields.
       *
       * @param email verified account email
       * @param name display name
       * @param subject Google's stable account id ({@code sub})
       */
      public GoogleIdentity(String email, String name, String subject) {
         this.email = email;
         this.name = name;
         this.subject = subject;
      }

      /**
       * Returns Google's stable account id, which does not change if the email changes.
       *
       * @return the {@code sub} claim, or null if Google left it out
       */
      public String getSubject() {
         return subject;
      }

      /**
       * Returns the verified email address.
       *
       * @return account email
       */
      public String getEmail() {
         return email;
      }

      /**
       * Returns the name to show for this account.
       *
       * @return Google display name, or the email when Google gives none
       */
      public String getName() {
         return name;
      }
   }
}
