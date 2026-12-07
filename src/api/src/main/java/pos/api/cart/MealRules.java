package pos.api.cart;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The rules for a meal in a shared cart. No database here, so it can be checked on its own.
 * The side and entree counts match My cart (lib/ticket.js) and the cashier's OrderDao.
 * A La Carte is left out on purpose: an entree on its own is not allowed in a shared cart.
 */
public final class MealRules {
   /** Sides and entrees each meal size holds, as {sides, entrees}. */
   private static final Map<String, int[]> SLOTS = new HashMap<String, int[]>();

   static {
      SLOTS.put("Bowl", new int[] {1, 1});
      SLOTS.put("Plate", new int[] {1, 2});
      SLOTS.put("Bigger Plate", new int[] {1, 3});
      SLOTS.put("Kids Meal", new int[] {1, 1});
   }

   /** Not created: every method is static. */
   private MealRules() {
   }

   /**
    * Reports whether a size name can start a meal in a shared cart. A La Carte returns false.
    *
    * @param sizeName menu item name of the size, such as "Plate"
    * @return true for Bowl, Plate, Bigger Plate, and Kids Meal
    */
   public static boolean isMealSize(String sizeName) {
      return SLOTS.containsKey(sizeName);
   }

   /**
    * Checks that a meal has the right size and the right number of sides and entrees.
    * A Bowl needs 1 side and 1 entree, a Plate 1 and 2, a Bigger Plate 1 and 3, a Kids Meal 1 and 1.
    *
    * @param sizeName menu item name of the chosen size
    * @param sizeCategory menu category of that item; must be "Size"
    * @param sideCount number of sides chosen
    * @param entreeCount number of entrees chosen
    * @throws IllegalArgumentException with a message for the customer, such as
    *         "Plate needs 1 side and 2 entrees.", if the meal is not allowed
    */
   public static void check(String sizeName, String sizeCategory, int sideCount, int entreeCount) {
      int[] slots = SLOTS.get(sizeName);
      if (!"Size".equals(sizeCategory) || slots == null) {
         throw new IllegalArgumentException(sizeName + " is not a meal size.");
      }
      if (sideCount != slots[0] || entreeCount != slots[1]) {
         throw new IllegalArgumentException(sizeName + " needs " + slots[0]
            + (slots[0] == 1 ? " side and " : " sides and ")
            + slots[1] + (slots[1] == 1 ? " entree." : " entrees."));
      }
   }

   /**
    * Works out a meal's price: the size price plus each entree's price. The side is included
    * in the size. A regular entree has a price of 0, so only premium entrees add an upcharge.
    *
    * @param sizePrice base price of the size item
    * @param entreePrices base price of each entree in the meal
    * @return the meal price in dollars, not rounded
    */
   public static double price(double sizePrice, List<Double> entreePrices) {
      double total = sizePrice;
      for (Double entreePrice : entreePrices) {
         total += entreePrice.doubleValue();
      }
      return total;
   }
}
