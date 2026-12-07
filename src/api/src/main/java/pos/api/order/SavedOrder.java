package pos.api.order;

/**
 * What the API sends back after an order is saved, so the cashier can see it worked.
 */
public class SavedOrder {
   /** The new order number shown to the cashier or customer. */
   private final int orderId;
   /** The new order number shown to the cashier or customer. */
   private final double subtotal;
   /** The new order number shown to the cashier or customer. */
   private final int lineCount;
   /** The new order number shown to the cashier or customer. */
   private final boolean inventoryUpdated;

   /**
    * Creates the saved-order result.
    *
    * @param orderId id of the new {@code orders} row
    * @param subtotal order total computed from database prices, rounded to cents
    * @param lineCount number of {@code order_item} rows written (a meal counts its size, sides, and entrees)
    * @param inventoryUpdated true if at least one inventory row was reduced by a recipe
    */
   public SavedOrder(int orderId, double subtotal, int lineCount, boolean inventoryUpdated) {
      this.orderId = orderId;
      this.subtotal = subtotal;
      this.lineCount = lineCount;
      this.inventoryUpdated = inventoryUpdated;
   }

   /**
    * Returns the new order number shown to the cashier or customer.
    *
    * @return order id
    */
   public int getOrderId() {
      return orderId;
   }

   /**
    * Returns the total the server charged, from database prices.
    *
    * @return subtotal in dollars
    */
   public double getSubtotal() {
      return subtotal;
   }

   /**
    * Returns how many order item rows were saved.
    *
    * @return number of order item rows
    */
   public int getLineCount() {
      return lineCount;
   }

   /**
    * Reports whether stock was reduced. False means none of the items had a recipe.
    *
    * @return true if any inventory row changed
    */
   public boolean getInventoryUpdated() {
      return inventoryUpdated;
   }
}
