package pos.api.cart;

import java.util.List;

/**
 * One meal in a shared cart: a size with its sides and entrees, the price worked out by the
 * server (see MealRules), and who added it.
 */
public class SharedCartMeal {
   /** The meal id used by the edit and remove routes. */
   private final int id;
   /** The meal id used by the edit and remove routes. */
   private final int sizeId;
   /** The meal id used by the edit and remove routes. */
   private final String sizeName;
   /** The meal id used by the edit and remove routes. */
   private final List<String> sideNames;
   /** The meal id used by the edit and remove routes. */
   private final List<Integer> sideIds;
   /** The meal id used by the edit and remove routes. */
   private final List<String> entreeNames;
   /** The meal id used by the edit and remove routes. */
   private final List<Integer> entreeIds;
   /** The meal id used by the edit and remove routes. */
   private final double price;
   /** The meal id used by the edit and remove routes. */
   private final String addedByEmail;
   /** The meal id used by the edit and remove routes. */
   private final String addedByName;

   /**
    * Creates a meal as loaded from {@code shared_cart_meal} and its meal items.
    *
    * @param id {@code shared_cart_meal.id}, used to edit or remove the meal
    * @param sizeId menu item id of the size
    * @param sizeName size name, such as "Plate"
    * @param sideNames side names, in the order they were picked
    * @param sideIds side menu item ids, in the same order as {@code sideNames}
    * @param entreeNames entree names, in the order they were picked
    * @param entreeIds entree menu item ids, in the same order as {@code entreeNames}
    * @param price meal price worked out by {@link MealRules#price}
    * @param addedByEmail email of the person who added the meal
    * @param addedByName name of the person who added the meal
    */
   public SharedCartMeal(int id, int sizeId, String sizeName, List<String> sideNames,
      List<Integer> sideIds, List<String> entreeNames, List<Integer> entreeIds, double price,
      String addedByEmail, String addedByName) {
      this.id = id;
      this.sizeId = sizeId;
      this.sizeName = sizeName;
      this.sideNames = sideNames;
      this.sideIds = sideIds;
      this.entreeNames = entreeNames;
      this.entreeIds = entreeIds;
      this.price = price;
      this.addedByEmail = addedByEmail;
      this.addedByName = addedByName;
   }

   /**
    * Returns the meal id used by the edit and remove routes.
    *
    * @return {@code shared_cart_meal.id}
    */
   public int getId() {
      return id;
   }

   /**
    * Returns the size item, so the editor can preselect it.
    *
    * @return size menu item id
    */
   public int getSizeId() {
      return sizeId;
   }

   /**
    * Returns the size name shown as the meal title.
    *
    * @return size name
    */
   public String getSizeName() {
      return sizeName;
   }

   /**
    * Returns the sides in the meal.
    *
    * @return side names
    */
   public List<String> getSideNames() {
      return sideNames;
   }

   /**
    * Returns the side ids, so the editor can preselect them.
    *
    * @return side menu item ids
    */
   public List<Integer> getSideIds() {
      return sideIds;
   }

   /**
    * Returns the entrees in the meal.
    *
    * @return entree names
    */
   public List<String> getEntreeNames() {
      return entreeNames;
   }

   /**
    * Returns the entree ids, so the editor can preselect them.
    *
    * @return entree menu item ids
    */
   public List<Integer> getEntreeIds() {
      return entreeIds;
   }

   /**
    * Returns the meal price: the size price plus any premium entree upcharge.
    *
    * @return price in dollars
    */
   public double getPrice() {
      return price;
   }

   /**
    * Returns who added the meal. Only that person can edit or remove it.
    *
    * @return email of the person who added it
    */
   public String getAddedByEmail() {
      return addedByEmail;
   }

   /**
    * Returns the name shown next to the meal.
    *
    * @return name of the person who added it
    */
   public String getAddedByName() {
      return addedByName;
   }
}
