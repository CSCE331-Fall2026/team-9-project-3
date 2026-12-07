package pos.api.auth;

/**
 * Checked exception for any sign-in or permission failure in the API.
 * The message is written for the person at the screen (for example "Sign in required.")
 * because {@code App} sends it back as the JSON {@code error} string with a 401 or 403.
 */
public class AuthException extends Exception {
   /**
    * Creates the exception with a message that is safe to show to the user.
    *
    * @param message plain-language reason the request was refused
    */
   public AuthException(String message) {
      super(message);
   }
}
