package pos.api.order;

import java.util.List;

/**
 * One meal the cashier is saving: a size plus the sides and entrees in it.
 * Prices are not included. OrderDao looks those up.
 */
public class MealSelection {
   /** The size of the meal. */
   private final int sizeId;
   /** The size of the meal. */
   private final List<Integer> sideIds;
   /** The size of the meal. */
   private final List<Integer> entreeIds;

   /**
    * Creates a meal selection from ids sent by the browser or loaded from a shared cart.
    *
    * @param sizeId menu item id of the size, such as Bowl or Plate
    * @param sideIds menu item ids of the chosen sides
    * @param entreeIds menu item ids of the chosen entrees
    */
   public MealSelection(int sizeId, List<Integer> sideIds, List<Integer> entreeIds) {
      this.sizeId = sizeId;
      this.sideIds = sideIds;
      this.entreeIds = entreeIds;
   }

   /**
    * Returns the size of the meal.
    *
    * @return size menu item id
    */
   public int getSizeId() {
      return sizeId;
   }

   /**
    * Returns the sides in the meal.
    *
    * @return side menu item ids
    */
   public List<Integer> getSideIds() {
      return sideIds;
   }

   /**
    * Returns the entrees in the meal.
    *
    * @return entree menu item ids
    */
   public List<Integer> getEntreeIds() {
      return entreeIds;
   }
}
