package pos.api.cart;

import java.util.List;

/** A cart snapshot for the signed-in customer. */
public record SharedCart(int id, String joinCode, String hostName, String status, String createdAt,
   boolean host, Integer orderId, List<Line> items, double subtotal) {

   public record Line(int id, String name, List<String> choices, int quantity, double total,
      String addedByName, boolean removable, boolean orderable) {}
}
