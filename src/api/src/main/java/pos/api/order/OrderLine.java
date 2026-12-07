package pos.api.order;

/**
 * One line of an order the cashier sends: which menu item and how many.
 * The price is not sent by the browser. OrderDao looks it up in menu_item.
 */
public class OrderLine {
   /** Which menu item this line sells. */
   private final int menuItemId;
   /** Which menu item this line sells. */
   private final int quantity;

   /**
    * Creates an order line.
    *
    * @param menuItemId menu item to sell
    * @param quantity how many; {@link OrderDao} rejects anything below 1
    */
   public OrderLine(int menuItemId, int quantity) {
      this.menuItemId = menuItemId;
      this.quantity = quantity;
   }

   /**
    * Returns which menu item this line sells.
    *
    * @return {@code menu_item.id}
    */
   public int getMenuItemId() {
      return menuItemId;
   }

   /**
    * Returns how many of the item to sell.
    *
    * @return quantity
    */
   public int getQuantity() {
      return quantity;
   }
}
