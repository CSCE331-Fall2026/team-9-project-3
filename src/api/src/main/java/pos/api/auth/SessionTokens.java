package pos.api.auth;

import com.fasterxml.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Issues and checks our own session tokens for the web app. A token is
 * {@code base64url(JSON payload) + "." + base64url(HMAC-SHA256 signature)}; the payload holds
 * the user's id, email, name, role, optional Google subject, and an expiry 12 hours out.
 * Tokens are not stored on the server, so restarting the API keeps everyone signed in as long
 * as {@code SESSION_SECRET} stays the same.
 */
public class SessionTokens {
   /** Encodes and decodes the JSON payload. */
   private static final ObjectMapper MAPPER = new ObjectMapper();
   /** URL-safe Base64 without padding, so tokens fit in a header. */
   private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
   /** Decoder matching {@link #B64}. */
   private static final Base64.Decoder B64D = Base64.getUrlDecoder();
   /** How long a token stays valid: 12 hours. */
   private static final long TTL_SECONDS = 60L * 60L * 12L;

   /** HMAC key from {@code SESSION_SECRET}. */
   private final byte[] secret;

   /**
    * Creates the signer.
    *
    * @param secret the {@code SESSION_SECRET} value used as the HMAC key
    * @throws IllegalStateException if the secret is null or blank, so the API refuses to start
    *         without one
    */
   public SessionTokens(String secret) {
      if (secret == null || secret.isBlank()) {
         throw new IllegalStateException("SESSION_SECRET is required");
      }
      this.secret = secret.getBytes(StandardCharsets.UTF_8);
   }

   /**
    * Creates a signed token for a user that is valid for 12 hours.
    *
    * @param employee the user to put in the token (any role)
    * @return the token string the browser stores and sends as {@code Authorization: Bearer ...}
    * @throws RuntimeException if JSON encoding or signing fails
    */
   public String issue(Employee employee) {
      try {
         Map<String, Object> payload = new HashMap<String, Object>();
         payload.put("sub", employee.getId());
         payload.put("email", employee.getEmail());
         payload.put("name", employee.getName());
         payload.put("role", employee.getRole());
         if (employee.getGoogleSubject() != null) {
            payload.put("googleSubject", employee.getGoogleSubject());
         }
         payload.put("exp", Instant.now().getEpochSecond() + TTL_SECONDS);
         String body = B64.encodeToString(MAPPER.writeValueAsBytes(payload));
         String signature = B64.encodeToString(hmac(body));
         return body + "." + signature;
      } catch (Exception e) {
         throw new RuntimeException("Could not issue session token", e);
      }
   }

   /**
    * Checks a token's signature in constant time, then its expiry, and rebuilds the user.
    *
    * @param token token string without the {@code Bearer } prefix
    * @return the user the token was issued for
    * @throws AuthException if the token is missing, malformed, signed with another secret,
    *         or expired ("Session expired. Please sign in again.")
    */
   public Employee verify(String token) throws AuthException {
      if (token == null || token.isBlank() || !token.contains(".")) {
         throw new AuthException("Missing or invalid session token.");
      }

      try {
         String[] parts = token.split("\\.", 2);
         String body = parts[0];
         String signature = parts[1];
         String expected = B64.encodeToString(hmac(body));
         if (!constantTimeEquals(expected, signature)) {
            throw new AuthException("Invalid session token.");
         }

         Map<?, ?> payload = MAPPER.readValue(B64D.decode(body), Map.class);
         Object expValue = payload.get("exp");
         long exp = expValue instanceof Number ? ((Number) expValue).longValue() : 0L;
         if (exp < Instant.now().getEpochSecond()) {
            throw new AuthException("Session expired. Please sign in again.");
         }

         int id = ((Number) payload.get("sub")).intValue();
         String email = String.valueOf(payload.get("email"));
         String name = String.valueOf(payload.get("name"));
         String role = String.valueOf(payload.get("role"));
         return new Employee(id, email, name, role, (String) payload.get("googleSubject"));
      } catch (AuthException e) {
         throw e;
      } catch (Exception e) {
         throw new AuthException("Invalid session token.");
      }
   }

   /**
    * Signs the encoded payload with HMAC-SHA256 and the session secret.
    *
    * @param body base64url-encoded payload
    * @return raw signature bytes
    * @throws Exception if the JVM has no HmacSHA256 support
    */
   private byte[] hmac(String body) throws Exception {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret, "HmacSHA256"));
      return mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
   }

   /**
    * Compares two strings without stopping at the first difference, so response timing
    * does not reveal how much of a forged signature was correct.
    *
    * @param a first string
    * @param b second string
    * @return true only if both are non-null, the same length, and equal
    */
   private static boolean constantTimeEquals(String a, String b) {
      if (a == null || b == null || a.length() != b.length()) {
         return false;
      }
      int result = 0;
      for (int i = 0; i < a.length(); i++) {
         result |= a.charAt(i) ^ b.charAt(i);
      }
      return result == 0;
   }
}
