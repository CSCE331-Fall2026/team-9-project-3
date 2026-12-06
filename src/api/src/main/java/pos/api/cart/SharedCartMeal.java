package pos.api.cart;

import java.util.List;

/**
 * One meal in a shared cart: a size with its sides and entrees, the price worked out by the
 * server (see MealRules), and who added it.
 */
public class SharedCartMeal {
   private final int id;
   private final String sizeName;
   private final List<String> sideNames;
   private final List<String> entreeNames;
   private final double price;
   private final String addedByEmail;
   private final String addedByName;

   public SharedCartMeal(int id, String sizeName, List<String> sideNames, List<String> entreeNames,
      double price, String addedByEmail, String addedByName) {
      this.id = id;
      this.sizeName = sizeName;
      this.sideNames = sideNames;
      this.entreeNames = entreeNames;
      this.price = price;
      this.addedByEmail = addedByEmail;
      this.addedByName = addedByName;
   }

   public int getId() {
      return id;
   }

   public String getSizeName() {
      return sizeName;
   }

   public List<String> getSideNames() {
      return sideNames;
   }

   public List<String> getEntreeNames() {
      return entreeNames;
   }

   public double getPrice() {
      return price;
   }

   public String getAddedByEmail() {
      return addedByEmail;
   }

   public String getAddedByName() {
      return addedByName;
   }
}
