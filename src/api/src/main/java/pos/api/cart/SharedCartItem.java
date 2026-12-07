package pos.api.cart;

/**
 * One line in a shared cart: a menu item someone added, and who added it.
 */
public class SharedCartItem {
   /** The line id used by the remove and quantity routes. */
   private final int id;
   /** The line id used by the remove and quantity routes. */
   private final int menuItemId;
   /** The line id used by the remove and quantity routes. */
   private final String name;
   /** The line id used by the remove and quantity routes. */
   private final double price;
   /** The line id used by the remove and quantity routes. */
   private final int quantity;
   /** The line id used by the remove and quantity routes. */
   private final String addedByEmail;
   /** The line id used by the remove and quantity routes. */
   private final String addedByName;

   /**
    * Creates an extra line from one {@code shared_cart_item} row joined to its menu item.
    *
    * @param id {@code shared_cart_item.id}, used to change or remove the line
    * @param menuItemId menu item on this line
    * @param name menu item name
    * @param price current menu price for one unit
    * @param quantity how many of the item this person added (1 to 99)
    * @param addedByEmail email of the person who added the line
    * @param addedByName name of the person who added the line
    */
   public SharedCartItem(int id, int menuItemId, String name, double price, int quantity,
      String addedByEmail, String addedByName) {
      this.id = id;
      this.menuItemId = menuItemId;
      this.name = name;
      this.price = price;
      this.quantity = quantity;
      this.addedByEmail = addedByEmail;
      this.addedByName = addedByName;
   }

   /**
    * Returns the line id used by the remove and quantity routes.
    *
    * @return {@code shared_cart_item.id}
    */
   public int getId() {
      return id;
   }

   /**
    * Returns which menu item this line is.
    *
    * @return {@code menu_item.id}
    */
   public int getMenuItemId() {
      return menuItemId;
   }

   /**
    * Returns the item name shown in the cart.
    *
    * @return menu item name
    */
   public String getName() {
      return name;
   }

   /**
    * Returns the price of one unit, read from the menu when the cart is loaded.
    *
    * @return unit price in dollars
    */
   public double getPrice() {
      return price;
   }

   /**
    * Returns how many of this item the person wants.
    *
    * @return quantity from 1 to 99
    */
   public int getQuantity() {
      return quantity;
   }

   /**
    * Returns who added the line. Only that person can change or remove it.
    *
    * @return email of the person who added it
    */
   public String getAddedByEmail() {
      return addedByEmail;
   }

   /**
    * Returns the name shown next to the line.
    *
    * @return name of the person who added it
    */
   public String getAddedByName() {
      return addedByName;
   }
}
