package pos.api.cart;

/**
 * One row of shared_cart. The join code is what the host gives to friends.
 */
public class SharedCart {
   /** The cart row id used by every cart query. */
   private final int id;
   /** The cart row id used by every cart query. */
   private final String joinCode;
   /** The cart row id used by every cart query. */
   private final String hostEmail;
   /** The cart row id used by every cart query. */
   private final String hostName;
   /** The cart row id used by every cart query. */
   private final String status;
   /** The cart row id used by every cart query. */
   private final String createdAt;
   /** The cart row id used by every cart query. */
   private final Integer orderId;
   /** The cart row id used by every cart query. */
   private final Double orderSubtotal;

   /**
    * Creates a cart from one {@code shared_cart} row.
    *
    * @param id {@code shared_cart.id}
    * @param joinCode 6 character code friends type to join, such as "K7QM4P"
    * @param hostEmail email of the customer who created the cart
    * @param hostName display name of the host
    * @param status {@code "open"}, {@code "placing"}, {@code "placed"}, or {@code "closed"}
    * @param createdAt creation time as text from the database
    * @param orderId pickup order the cart became, or null until the host places it
    * @param orderSubtotal saved total of that order, or null until placed
    */
   public SharedCart(int id, String joinCode, String hostEmail, String hostName, String status,
      String createdAt, Integer orderId, Double orderSubtotal) {
      this.id = id;
      this.joinCode = joinCode;
      this.hostEmail = hostEmail;
      this.hostName = hostName;
      this.status = status;
      this.createdAt = createdAt;
      this.orderId = orderId;
      this.orderSubtotal = orderSubtotal;
   }

   /**
    * Returns the cart row id used by every cart query.
    *
    * @return {@code shared_cart.id}
    */
   public int getId() {
      return id;
   }

   /**
    * Returns the code the host shares with friends.
    *
    * @return 6 character upper-case join code
    */
   public String getJoinCode() {
      return joinCode;
   }

   /**
    * Returns the host's email. Only this account may place or close the cart.
    *
    * @return host email
    */
   public String getHostEmail() {
      return hostEmail;
   }

   /**
    * Returns the host name shown to friends and on the cashier ticket.
    *
    * @return host display name
    */
   public String getHostName() {
      return hostName;
   }

   /**
    * Returns where the cart is in its life: open for adding, placing while checkout runs,
    * placed once it became an order, or closed by the host.
    *
    * @return cart status
    */
   public String getStatus() {
      return status;
   }

   /**
    * Returns when the cart was created.
    *
    * @return timestamp text from the database
    */
   public String getCreatedAt() {
      return createdAt;
   }

   /**
    * Returns the pickup order this cart became.
    *
    * @return order id, or null while the cart is still open
    */
   public Integer getOrderId() {
      return orderId;
   }

   /**
    * Returns the total saved on the pickup order, so friends see the same number the cashier does.
    *
    * @return order total in dollars, or null while the cart is still open
    */
   public Double getOrderSubtotal() {
      return orderSubtotal;
   }
}
