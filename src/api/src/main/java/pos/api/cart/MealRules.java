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
   private static final Map<String, int[]> SLOTS = new HashMap<String, int[]>();

   static {
      SLOTS.put("Bowl", new int[] {1, 1});
      SLOTS.put("Plate", new int[] {1, 2});
      SLOTS.put("Bigger Plate", new int[] {1, 3});
      SLOTS.put("Kids Meal", new int[] {1, 1});
   }

   private MealRules() {
   }

   /** True if this size name can start a meal in a shared cart. */
   public static boolean isMealSize(String sizeName) {
      return SLOTS.containsKey(sizeName);
   }

   /** Throws IllegalArgumentException with a message for the customer if the meal is not allowed. */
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
    * The meal price: the size price plus each entree's price. The side is included in the size.
    * A regular entree has a price of 0, so only premium entrees add an upcharge.
    */
   public static double price(double sizePrice, List<Double> entreePrices) {
      double total = sizePrice;
      for (Double entreePrice : entreePrices) {
         total += entreePrice.doubleValue();
      }
      return total;
   }
}
