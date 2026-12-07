package pos.api.menu;

/**
 * One row of menu_item. Adapted from Project 2 for the HTTP API.
 * Nutrition columns are nullable in the schema, so they are Integer (null = unknown).
 * imageUrl is optional; the customer menu falls back to a category placeholder.
 */
public class MenuItem {
   /** The database id that orders and carts use to point at this item. */
   private final int id;
   /** The database id that orders and carts use to point at this item. */
   private final String name;
   /** The database id that orders and carts use to point at this item. */
   private final String category;
   /** The database id that orders and carts use to point at this item. */
   private final double basePrice;
   /** The database id that orders and carts use to point at this item. */
   private final boolean available;
   /** The database id that orders and carts use to point at this item. */
   private final Integer calorie;
   /** The database id that orders and carts use to point at this item. */
   private final Integer protein;
   /** The database id that orders and carts use to point at this item. */
   private final Integer fat;
   /** The database id that orders and carts use to point at this item. */
   private final Integer carbohydrates;
   /** The database id that orders and carts use to point at this item. */
   private final String allergens;
   /** The database id that orders and carts use to point at this item. */
   private final String imageUrl;

   /**
    * Creates a menu item from one database row.
    *
    * @param id {@code menu_item.id}
    * @param name item name, such as "Orange Chicken"
    * @param category menu category, such as "Entree", "Side", "Drink", or a meal size
    * @param basePrice price in dollars before any meal-size upcharge
    * @param available whether the item is currently for sale
    * @param calorie calories, or null if unknown
    * @param protein grams of protein, or null if unknown
    * @param fat grams of fat, or null if unknown
    * @param carbohydrates grams of carbohydrates, or null if unknown
    * @param allergens comma-separated allergen list, or null
    * @param imageUrl path or URL of the item picture, or null to use a category placeholder
    */
   public MenuItem(int id, String name, String category, double basePrice, boolean available,
                   Integer calorie, Integer protein, Integer fat, Integer carbohydrates,
                   String allergens, String imageUrl) {
      this.id = id;
      this.name = name;
      this.category = category;
      this.basePrice = basePrice;
      this.available = available;
      this.calorie = calorie;
      this.protein = protein;
      this.fat = fat;
      this.carbohydrates = carbohydrates;
      this.allergens = allergens;
      this.imageUrl = imageUrl;
   }

   /**
    * Returns the database id that orders and carts use to point at this item.
    *
    * @return {@code menu_item.id}
    */
   public int getId() {
      return id;
   }

   /**
    * Returns the item name shown on the menu and tickets.
    *
    * @return item name
    */
   public String getName() {
      return name;
   }

   /**
    * Returns the category the menu tabs group this item under.
    *
    * @return category name
    */
   public String getCategory() {
      return category;
   }

   /**
    * Returns the price stored in the database. Order totals are computed from this on the
    * server, never from a price the browser sends.
    *
    * @return price in dollars
    */
   public double getBasePrice() {
      return basePrice;
   }

   /**
    * Reports whether the item can be ordered right now.
    *
    * @return true if {@code is_available} is set
    */
   public boolean isAvailable() {
      return available;
   }

   /**
    * Returns calories per serving.
    *
    * @return calories, or null when the database has no value
    */
   public Integer getCalorie() {
      return calorie;
   }

   /**
    * Returns protein per serving.
    *
    * @return grams, or null when unknown
    */
   public Integer getProtein() {
      return protein;
   }

   /**
    * Returns fat per serving.
    *
    * @return grams, or null when unknown
    */
   public Integer getFat() {
      return fat;
   }

   /**
    * Returns carbohydrates per serving.
    *
    * @return grams, or null when unknown
    */
   public Integer getCarbohydrates() {
      return carbohydrates;
   }

   /**
    * Returns the allergens listed for the item.
    *
    * @return comma-separated allergens, or null if none are recorded
    */
   public String getAllergens() {
      return allergens;
   }

   /**
    * Returns the picture shown on the customer menu card.
    *
    * @return image path or URL, or null to fall back to a category placeholder
    */
   public String getImageUrl() {
      return imageUrl;
   }
}
