package pos.api.cart;

import java.util.Arrays;
import java.util.Collections;

/** Standalone checks for shared cart meal rules; no database required. */
public class MealRulesTest {
   public static void main(String[] args) {
      // Counts that are allowed.
      MealRules.check("Bowl", "Size", 1, 1);
      MealRules.check("Plate", "Size", 1, 2);
      MealRules.check("Bigger Plate", "Size", 1, 3);
      MealRules.check("Kids Meal", "Size", 1, 1);

      // A Plate refuses a third entree, and a meal needs its side.
      refuses("Plate", "Size", 1, 3);
      refuses("Plate", "Size", 1, 1);
      refuses("Bowl", "Size", 0, 1);
      refuses("Bigger Plate", "Size", 2, 3);

      // An entree alone, A La Carte, an unknown size, and a non-size item are not meals.
      refuses("A La Carte", "Size", 0, 1);
      refuses("Orange Chicken", "Entree", 0, 0);
      refuses("Bowl", "Side", 1, 1);
      check(!MealRules.isMealSize("A La Carte"), "A La Carte must not be a meal size");
      check(MealRules.isMealSize("Plate"), "Plate must be a meal size");

      // Price: size plus entree upcharges. Regular entrees add nothing.
      check(MealRules.price(9.0, Arrays.asList(0.0, 0.0)) == 9.0, "Regular entrees add nothing");
      check(Math.abs(MealRules.price(9.0, Arrays.asList(0.0, 1.5)) - 10.5) < 0.0001,
         "A premium entree adds its upcharge");
      check(MealRules.price(7.0, Collections.<Double>emptyList()) == 7.0, "No entrees is the size price");

      System.out.println("Meal rule checks passed.");
   }

   private static void refuses(String size, String category, int sides, int entrees) {
      try {
         MealRules.check(size, category, sides, entrees);
      } catch (IllegalArgumentException expected) {
         return;
      }
      throw new AssertionError("Should refuse " + size + " with " + sides + " sides and " + entrees + " entrees");
   }

   private static void check(boolean condition, String message) {
      if (!condition) {
         throw new AssertionError(message);
      }
   }
}
