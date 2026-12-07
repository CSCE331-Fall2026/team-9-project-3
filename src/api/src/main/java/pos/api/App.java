package pos.api;

import io.javalin.Javalin;
import io.javalin.http.Context;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import pos.api.auth.AuthException;
import pos.api.auth.AuthService;
import pos.api.auth.Employee;
import pos.api.auth.EmployeeDao;
import pos.api.auth.GoogleTokenVerifier;
import pos.api.auth.SessionTokens;
import pos.api.cart.SharedCart;
import pos.api.cart.SharedCartDao;
import pos.api.cart.SharedCartItem;
import pos.api.cart.SharedCartMeal;
import pos.api.db.Database;
import pos.api.inventory.InventoryDao;
import pos.api.menu.MenuDao;
import pos.api.menu.MenuItem;
import pos.api.order.MealSelection;
import pos.api.order.OrderDao;
import pos.api.order.OrderLine;
import pos.api.order.SalesSummaryDao;
import pos.api.order.SavedOrder;
import pos.api.order.TicketDao;

/**
 * Entry point and HTTP layer of the Team 9 POS API. Registers every Javalin route, checks the
 * caller's session and role, reads the JSON body, calls the DAO that does the work, and replies with
 * JSON. Errors come back as {@code {"error": "message"}} with status 400, 401, 403, 404, 500, or 503.
 * SQL lives in the DAOs, never here.
 */
public class App {
   /** Not created: the API runs from the static {@link #main} method. */
   private App() {
   }

   /**
    * Starts the API. Builds the DAOs and the auth service, allows CORS from any origin (the web app
    * is on another host), registers the routes, maps any {@link AuthException} to a 401, and listens
    * on {@code PORT} (8080 by default).
    *
    * @param args ignored; configuration comes from environment variables
    */
   public static void main(String[] args) {
      int port = readPort();
      MenuDao menuDao = new MenuDao();
      OrderDao orderDao = new OrderDao();
      InventoryDao inventoryDao = new InventoryDao();
      SalesSummaryDao salesSummaryDao = new SalesSummaryDao();
      SharedCartDao sharedCartDao = new SharedCartDao();
      TicketDao ticketDao = new TicketDao(sharedCartDao);
      AuthService authService = buildAuthService();

      Javalin app = Javalin.create(config -> {
         config.bundledPlugins.enableCors(cors -> {
            cors.addRule(rule -> {
               rule.anyHost();
            });
         });
      });

      app.get("/health", App::health);
      app.get("/api/health", App::health);
      app.get("/api/menu", ctx -> menu(ctx, menuDao));

      app.post("/api/auth/google", ctx -> loginGoogle(ctx, authService, false));
      app.post("/api/auth/customer/google", ctx -> loginGoogle(ctx, authService, true));
      app.get("/api/auth/me", ctx -> me(ctx, authService));

      app.get("/api/cashier/home", ctx -> roleHome(ctx, authService, "cashier"));
      app.get("/api/manager/home", ctx -> roleHome(ctx, authService, "manager"));

      app.get("/api/manager/inventory", ctx -> inventory(ctx, authService, inventoryDao));
      app.get("/api/manager/sales-summary",
         ctx -> salesSummary(ctx, authService, salesSummaryDao));

      app.get("/api/cashier/tickets", ctx -> tickets(ctx, authService, ticketDao));

      app.post("/api/orders", ctx -> createOrder(ctx, authService, orderDao, false));
      app.post("/api/customer/orders", ctx -> createOrder(ctx, authService, orderDao, true));

      app.post("/api/shared-carts", ctx -> createSharedCart(ctx, authService, sharedCartDao));
      app.get("/api/shared-carts/mine", ctx -> mySharedCart(ctx, authService, sharedCartDao));
      app.post("/api/shared-carts/close-mine",
         ctx -> closeMySharedCart(ctx, authService, sharedCartDao));
      app.post("/api/shared-carts/join", ctx -> joinSharedCart(ctx, authService, sharedCartDao));
      app.get("/api/shared-carts/{code}", ctx -> viewSharedCart(ctx, authService, sharedCartDao));
      app.post("/api/shared-carts/{code}/items",
         ctx -> addSharedCartItem(ctx, authService, sharedCartDao));
      app.delete("/api/shared-carts/{code}/items/{id}",
         ctx -> removeSharedCartLine(ctx, authService, sharedCartDao, false));
      app.patch("/api/shared-carts/{code}/items/{id}",
         ctx -> updateSharedCartItem(ctx, authService, sharedCartDao));
      app.post("/api/shared-carts/{code}/meals",
         ctx -> addSharedCartMeal(ctx, authService, sharedCartDao));
      app.put("/api/shared-carts/{code}/meals/{id}",
         ctx -> updateSharedCartMeal(ctx, authService, sharedCartDao));
      app.delete("/api/shared-carts/{code}/meals/{id}",
         ctx -> removeSharedCartLine(ctx, authService, sharedCartDao, true));
      app.post("/api/shared-carts/{code}/checkout",
         ctx -> checkoutSharedCart(ctx, authService, sharedCartDao, orderDao));

      app.exception(AuthException.class, (e, ctx) -> {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(401).json(error);
      });

      app.start(port);
      System.out.println("Team 9 API listening on port " + port);
   }

   /**
    * Builds the auth service from {@code GOOGLE_CLIENT_ID} and {@code SESSION_SECRET}. If the secret
    * is missing it uses a random one for this process and prints a warning, so every token is lost on restart.
    *
    * @return the auth service used by every protected route
    */
   private static AuthService buildAuthService() {
      String googleClientId = envOrEmpty("GOOGLE_CLIENT_ID");
      String sessionSecret = envOrEmpty("SESSION_SECRET");
      if (sessionSecret.isBlank()) {
         sessionSecret = UUID.randomUUID().toString();
         System.out.println("WARNING: SESSION_SECRET not set; using a temporary secret for this process.");
      }
      return new AuthService(
         new GoogleTokenVerifier(googleClientId),
         new EmployeeDao(),
         new SessionTokens(sessionSecret));
   }

   /**
    * {@code GET /api/health}: reports whether the API is up and can open a database connection.
    *
    * @param ctx Javalin request and response; replies {@code {"status":"ok","database":"connected"}},
    *        or 503 with {@code "database":"error"} and a message
    */
   private static void health(Context ctx) {
      Map<String, Object> body = new HashMap<String, Object>();
      body.put("status", "ok");

      Connection conn = null;
      try {
         conn = Database.open();
         body.put("database", "connected");
         ctx.json(body);
      } catch (Exception e) {
         body.put("database", "error");
         body.put("message", e.getMessage());
         ctx.status(503).json(body);
      } finally {
         Database.close(conn);
      }
   }

   /**
    * {@code GET /api/menu}: replies with every available menu item as a JSON list. Public.
    *
    * @param ctx Javalin request and response
    * @param menuDao reads {@code menu_item}
    */
   private static void menu(Context ctx, MenuDao menuDao) {
      try {
         List<MenuItem> items = menuDao.loadAvailable();
         ctx.json(items);
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code POST /api/auth/google} and {@code /api/auth/customer/google}: exchanges a Google ID
    * token in the body ({@code {"idToken": "..."}}) for our session token.
    *
    * @param ctx Javalin request and response; 401 if Google or the employee list refuses the account
    * @param authService does the verification and issues the token
    * @param customer true for the customer route (any Google account), false for employees only
    */
   private static void loginGoogle(Context ctx, AuthService authService, boolean customer) {
      try {
         Map<?, ?> body = ctx.bodyAsClass(Map.class);
         Object rawToken = body == null ? null : body.get("idToken");
         String idToken = rawToken == null ? null : String.valueOf(rawToken);
         ctx.json(customer ? authService.loginCustomerWithGoogle(idToken) : authService.loginWithGoogle(idToken));
      } catch (AuthException e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(401).json(error);
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", "Could not complete Google sign-in: " + e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code GET /api/auth/me}: replies with the signed-in user so the web app can restore a session.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @throws AuthException if the token is missing or invalid (sent as 401)
    */
   private static void me(Context ctx, AuthService authService) throws AuthException {
      Employee employee = authService.requireUser(ctx.header("Authorization"));
      Map<String, Object> body = new HashMap<String, Object>();
      body.put("user", AuthService.userMap(employee));
      ctx.json(body);
   }

   /**
    * {@code GET /api/cashier/home} and {@code /api/manager/home}: confirms the caller has the
    * role for that home screen and replies with a welcome message and the user.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param requiredRole {@code "cashier"} or {@code "manager"}; any other employee role gets 403
    * @throws AuthException if the caller is not a signed-in employee (sent as 401)
    */
   private static void roleHome(Context ctx, AuthService authService, String requiredRole)
      throws AuthException {
      Employee employee = authService.requireEmployee(ctx.header("Authorization"));
      if (!requiredRole.equalsIgnoreCase(employee.getRole())) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", "Your role cannot open the " + requiredRole + " interface.");
         ctx.status(403).json(error);
         return;
      }

      Map<String, Object> body = new HashMap<String, Object>();
      body.put("message", "Welcome to the " + requiredRole + " POS.");
      body.put("user", AuthService.userMap(employee));
      ctx.json(body);
   }

   /**
    * {@code GET /api/cashier/tickets}: the latest pickup tickets for the cashier. A placed shared
    * cart is one group ticket. Responses are not cached.
    * Reply: {@code [{"orderId": 12, "group": true, "customerName": "Amy", "joinCode": "K7QM4P",
    * "status": "placed", "minutesAgo": 3, "subtotal": 15.5, "lines": [{"name": "Plate",
    * "detail": "Chow Mein, Orange Chicken, ...", "quantity": 1, "price": 10.5, "addedBy": "Amy"}]}]}
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param ticketDao builds the tickets
    * @throws AuthException if the caller is not a signed-in employee (403 for a manager)
    */
   private static void tickets(Context ctx, AuthService authService, TicketDao ticketDao)
      throws AuthException {
      Employee employee = authService.requireEmployee(ctx.header("Authorization"));
      if (!"cashier".equalsIgnoreCase(employee.getRole())) {
         ctx.status(403).json(Map.of("error", "Only a cashier can view pickup tickets."));
         return;
      }

      ctx.header("Cache-Control", "no-store");
      try {
         ctx.json(ticketDao.loadTickets());
      } catch (Exception e) {
         ctx.status(500).json(Map.of("error", "Could not load pickup tickets. Please try again."));
         System.err.println("Could not load pickup tickets: " + e.getMessage());
      }
   }

   /**
    * {@code GET /api/manager/sales-summary?days=0|1|7|30}: order count, sales total, average order,
    * daily totals, and the latest orders in the window. {@code days=0} covers all order history,
    * including Project 2, with monthly totals. {@code days} defaults to 1; any other value is a 400.
    * Reply: {@code {"days": 7, "orderCount": 12, "salesTotal": 154.5, "averageOrder": 12.88,
    * "recentOrders": [{"id": 14, "orderType": "in-store", "status": "open", "total": 10.5,
    * "minutesAgo": 5}], "daily": [...]}}
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param salesSummaryDao runs the summary queries
    * @throws AuthException if the caller is not a signed-in employee (403 for a cashier)
    */
   private static void salesSummary(Context ctx, AuthService authService,
      SalesSummaryDao salesSummaryDao) throws AuthException {
      Employee employee = authService.requireEmployee(ctx.header("Authorization"));
      if (!"manager".equalsIgnoreCase(employee.getRole())) {
         ctx.status(403).json(Map.of("error", "Only a manager can view the sales summary."));
         return;
      }

      String rawDays = ctx.queryParam("days");
      int days = 1;
      if (rawDays != null && !rawDays.isBlank()) {
         if (!rawDays.equals("0") && !rawDays.equals("1") && !rawDays.equals("7")
            && !rawDays.equals("30")) {
            ctx.status(400).json(Map.of("error", "days must be 0 (all history), 1, 7, or 30."));
            return;
         }
         days = Integer.parseInt(rawDays);
      }

      ctx.header("Cache-Control", "no-store");
      try {
         ctx.json(salesSummaryDao.loadSummary(days));
      } catch (Exception e) {
         ctx.status(500).json(Map.of("error", "Could not load the sales summary. Please try again."));
         System.err.println("Could not load sales summary: " + e.getMessage());
      }
   }

   /**
    * {@code GET /api/manager/inventory}: every inventory row with quantity on hand and reorder level.
    * Responses are not cached.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param inventoryDao reads {@code inventory_item}
    * @throws AuthException if the caller is not a signed-in employee (403 for a cashier)
    */
   private static void inventory(Context ctx, AuthService authService, InventoryDao inventoryDao)
      throws AuthException {
      Employee employee = authService.requireEmployee(ctx.header("Authorization"));
      if (!"manager".equalsIgnoreCase(employee.getRole())) {
         ctx.status(403).json(Map.of("error", "Only a manager can view inventory."));
         return;
      }

      ctx.header("Cache-Control", "no-store");
      try {
         ctx.json(inventoryDao.loadAll());
      } catch (Exception e) {
         ctx.status(500).json(Map.of("error", "Could not load inventory. Please try again."));
         System.err.println("Could not load inventory: " + e.getMessage());
      }
   }

   /**
    * {@code POST /api/orders} (cashier) and {@code /api/customer/orders} (customer pickup): saves
    * an order. Prices come from the database, not the body.
    * Body: {@code {"meals":[{"sizeId":2,"sideIds":[20],"entreeIds":[8,14]}], "items":[{"menuItemId":4,"quantity":1}]}}
    * Reply (201): {@code {"orderId": 91501, "subtotal": 13.50, "lineCount": 5, "inventoryUpdated": true}}
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param orderDao saves the order
    * @param pickup true for the customer pickup route, false for the cashier route
    * @throws AuthException if the caller is not signed in, or a customer token has no Google subject
    */
   private static void createOrder(Context ctx, AuthService authService, OrderDao orderDao,
      boolean pickup) throws AuthException {
      String authorization = ctx.header("Authorization");
      Employee user = pickup ? authService.requireUser(authorization)
         : authService.requireEmployee(authorization);
      String requiredRole = pickup ? "customer" : "cashier";
      if (!requiredRole.equalsIgnoreCase(user.getRole())) {
         ctx.status(403).json(Map.of("error", "Only a " + requiredRole + " can create this order."));
         return;
      }
      if (pickup && user.getGoogleSubject() == null) {
         throw new AuthException("Sign out and sign in again with Google to place a pickup order.");
      }

      Map<?, ?> body;
      try {
         body = ctx.bodyAsClass(Map.class);
      } catch (Exception e) {
         ctx.status(400).json(Map.of("error", "Send a valid JSON order."));
         return;
      }

      try {
         List<MealSelection> meals = readMeals(body);
         List<OrderLine> extras = readOrderLines(body);
         ctx.status(201).json(pickup ? orderDao.createPickupOrder(extras, meals, user)
            : orderDao.createOrder(extras, meals));
      } catch (IllegalArgumentException e) {
         ctx.status(400).json(Map.of("error", e.getMessage()));
      } catch (Exception e) {
         ctx.status(500).json(Map.of("error", "Could not save the order. Please try again."));
         System.err.println("Could not save the order: " + e.getMessage());
      }
   }

   /**
    * {@code POST /api/shared-carts}: creates a fresh shared cart for the signed-in customer and
    * replies (201) with it and its join code. Any open cart they already host is closed first so each
    * create gets a new code.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void createSharedCart(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         sharedCartDao.closeOpenByHost(customer.getEmail());
         SharedCart cart = sharedCartDao.create(customer.getEmail(), customer.getName());
         Map<String, Object> body = new HashMap<String, Object>();
         body.put("cart", cart);
         ctx.status(201).json(body);
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code GET /api/shared-carts/mine}: the customer's open hosted cart, so it is still there
    * after a refresh. Replies {@code {"cart": {...}}} or {@code {"cart": null}}.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void mySharedCart(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         Map<String, Object> body = new HashMap<String, Object>();
         body.put("cart", sharedCartDao.findOpenByHost(customer.getEmail()));
         ctx.json(body);
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code POST /api/shared-carts/close-mine}: closes the customer's open hosted cart and replies
    * 204. The host does this on purpose; sign-out does not call this route.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void closeMySharedCart(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         sharedCartDao.closeOpenByHost(customer.getEmail());
         ctx.status(204);
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code POST /api/shared-carts/join}: a customer joins with the code the host gave them.
    * Body: {@code {"joinCode": "K7QM4P"}}. Replies like {@link #sendSharedCart}, or 404 for a wrong
    * or closed code.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void joinSharedCart(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         Map<?, ?> body = ctx.bodyAsClass(Map.class);
         Object rawCode = body == null ? null : body.get("joinCode");
         String code = rawCode == null ? "" : String.valueOf(rawCode);
         sendSharedCart(ctx, sharedCartDao, sharedCartDao.findVisibleByCode(code));
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code GET /api/shared-carts/{code}}: the current cart, items, meals, and subtotal, for
    * refreshing or polling. Same reply as joining; still works after the order is placed.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void viewSharedCart(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         sendSharedCart(ctx, sharedCartDao, sharedCartDao.findVisibleByCode(ctx.pathParam("code")));
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code POST /api/shared-carts/{code}/items}: adds one of a side, appetizer, or drink. Works for
    * the host and for people who joined. Body: {@code {"menuItemId": 24}}. Replies with the cart; 404
    * for a wrong or closed code, 400 when the item is missing, unavailable, or must be in a meal.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void addSharedCartItem(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         SharedCart cart = sharedCartDao.findOpenByCode(ctx.pathParam("code"));
         if (cart == null) {
            sendSharedCart(ctx, sharedCartDao, null);
            return;
         }

         Map<?, ?> body = ctx.bodyAsClass(Map.class);
         Object rawId = body == null ? null : body.get("menuItemId");
         if (!(rawId instanceof Number)) {
            Map<String, String> error = new HashMap<String, String>();
            error.put("error", "Pick a menu item to add.");
            ctx.status(400).json(error);
            return;
         }

         if (!sharedCartDao.addItem(cart.getId(), ((Number) rawId).intValue(),
            customer.getEmail(), customer.getName())) {
            Map<String, String> error = new HashMap<String, String>();
            error.put("error", "That item is not available.");
            ctx.status(400).json(error);
            return;
         }
         sendSharedCart(ctx, sharedCartDao, cart);
      } catch (IllegalArgumentException e) {
         sendError(ctx, 400, e.getMessage());
      } catch (Exception e) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", e.getMessage());
         ctx.status(500).json(error);
      }
   }

   /**
    * {@code POST /api/shared-carts/{code}/meals}: adds one meal. Works for the host and for people
    * who joined. Body: {@code {"sizeId": 2, "sideIds": [20], "entreeIds": [8, 17]}}. Replies with the
    * cart; 404 for a wrong or closed code, 400 when the meal breaks the rules (for example a third
    * entree on a Plate).
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void addSharedCartMeal(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         SharedCart cart = sharedCartDao.findOpenByCode(ctx.pathParam("code"));
         if (cart == null) {
            sendSharedCart(ctx, sharedCartDao, null);
            return;
         }

         Map<?, ?> body = ctx.bodyAsClass(Map.class);
         MealSelection meal = readMeal(body);
         sharedCartDao.addMeal(cart.getId(), meal, customer.getEmail(), customer.getName());
         sendSharedCart(ctx, sharedCartDao, cart);
      } catch (IllegalArgumentException e) {
         sendError(ctx, 400, e.getMessage());
      } catch (Exception e) {
         sendError(ctx, 500, "Could not add that meal. Please try again.");
         System.err.println("Could not add a shared cart meal: " + e.getMessage());
      }
   }

   /**
    * {@code PATCH /api/shared-carts/{code}/items/{id}}: changes the quantity of an extra line the
    * signed-in customer added. Body: {@code {"quantity": 2}}, 1 to 99. Replies with the cart; 404
    * when the line is missing or someone else added it, 400 for a bad quantity.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void updateSharedCartItem(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }
      try {
         SharedCart cart = sharedCartDao.findOpenByCode(ctx.pathParam("code"));
         if (cart == null) {
            sendSharedCart(ctx, sharedCartDao, null);
            return;
         }
         int lineId = sharedLineId(ctx);
         if (lineId < 0) {
            return;
         }
         Map<?, ?> body = ctx.bodyAsClass(Map.class);
         Object raw = body == null ? null : body.get("quantity");
         if (!(raw instanceof Number)) {
            sendError(ctx, 400, "Quantity has to be a number from 1 to 99.");
            return;
         }
         boolean updated = sharedCartDao.setItemQuantity(cart.getId(), lineId,
            customer.getEmail(), ((Number) raw).intValue());
         if (!updated) {
            sendError(ctx, 404, "That line is not in this cart, or someone else added it.");
            return;
         }
         sendSharedCart(ctx, sharedCartDao, cart);
      } catch (IllegalArgumentException e) {
         sendError(ctx, 400, e.getMessage());
      } catch (Exception e) {
         sendError(ctx, 500, "Could not update that quantity. Please try again.");
         System.err.println("Could not update a shared cart quantity: " + e.getMessage());
      }
   }

   /**
    * {@code PUT /api/shared-carts/{code}/meals/{id}}: replaces a meal the signed-in customer added.
    * Body matches adding a meal. A meal that breaks the rules is refused with 400 and the old meal stays.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @throws AuthException if the caller is not signed in
    */
   private static void updateSharedCartMeal(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }
      try {
         SharedCart cart = sharedCartDao.findOpenByCode(ctx.pathParam("code"));
         if (cart == null) {
            sendSharedCart(ctx, sharedCartDao, null);
            return;
         }
         int lineId = sharedLineId(ctx);
         if (lineId < 0) {
            return;
         }
         Map<?, ?> body = ctx.bodyAsClass(Map.class);
         boolean updated = sharedCartDao.replaceMeal(cart.getId(), lineId, readMeal(body),
            customer.getEmail());
         if (!updated) {
            sendError(ctx, 404, "That meal is not in this cart, or someone else added it.");
            return;
         }
         sendSharedCart(ctx, sharedCartDao, cart);
      } catch (IllegalArgumentException e) {
         sendError(ctx, 400, e.getMessage());
      } catch (Exception e) {
         sendError(ctx, 500, "Could not update that meal. Please try again.");
         System.err.println("Could not update a shared cart meal: " + e.getMessage());
      }
   }

   /**
    * Reads the {@code {id}} path parameter as a line id, sending a 400 if it is not a number.
    *
    * @param ctx Javalin request and response
    * @return the id, or -1 after a 400 was already sent
    */
   private static int sharedLineId(Context ctx) {
      try {
         return Integer.parseInt(ctx.pathParam("id"));
      } catch (NumberFormatException e) {
         sendError(ctx, 400, "That is not a valid line id.");
         return -1;
      }
   }

   /**
    * {@code DELETE /api/shared-carts/{code}/meals/{id}} and {@code .../items/{id}}: removes a meal
    * or an extra line the signed-in customer added. Replies with the cart; 404 for a wrong or closed
    * code, or when that line is not in this cart or was added by someone else.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @param meal true to remove a meal, false to remove an extra line
    * @throws AuthException if the caller is not signed in
    */
   private static void removeSharedCartLine(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao, boolean meal) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }

      try {
         SharedCart cart = sharedCartDao.findOpenByCode(ctx.pathParam("code"));
         if (cart == null) {
            sendSharedCart(ctx, sharedCartDao, null);
            return;
         }

         int lineId;
         try {
            lineId = Integer.parseInt(ctx.pathParam("id"));
         } catch (NumberFormatException e) {
            sendError(ctx, 400, "That is not a valid line id.");
            return;
         }

         boolean removed = meal
            ? sharedCartDao.removeMeal(cart.getId(), lineId, customer.getEmail())
            : sharedCartDao.removeItem(cart.getId(), lineId, customer.getEmail());
         if (!removed) {
            sendError(ctx, 404, "That line is not in this cart, or someone else added it.");
            return;
         }
         sendSharedCart(ctx, sharedCartDao, cart);
      } catch (Exception e) {
         sendError(ctx, 500, "Could not remove that line. Please try again.");
         System.err.println("Could not remove a shared cart line: " + e.getMessage());
      }
   }

   /**
    * {@code POST /api/shared-carts/{code}/checkout}: the host places the open shared cart as one
    * pickup order. Prices come from the menu table, not the browser. The cart is moved to
    * {@code placing} first so a double tap cannot make two orders, and back to open if saving fails.
    * A second call after success returns the same order.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @param sharedCartDao shared cart reads and writes
    * @param orderDao saves the pickup order
    * @throws AuthException if the caller is not signed in or the token has no Google subject
    */
   private static void checkoutSharedCart(Context ctx, AuthService authService,
      SharedCartDao sharedCartDao, OrderDao orderDao) throws AuthException {
      Employee customer = requireCustomer(ctx, authService);
      if (customer == null) {
         return;
      }
      if (customer.getGoogleSubject() == null) {
         throw new AuthException("Sign out and sign in again with Google to place a pickup order.");
      }

      String code = ctx.pathParam("code");
      try {
         SharedCart cart = sharedCartDao.findVisibleByCode(code);
         if (cart == null) {
            sendSharedCart(ctx, sharedCartDao, null);
            return;
         }
         if (!cart.getHostEmail().equalsIgnoreCase(customer.getEmail())) {
            sendError(ctx, 403, "Only the host can place the group order.");
            return;
         }
         if (SharedCartDao.STATUS_PLACED.equals(cart.getStatus())) {
            sendSharedCart(ctx, sharedCartDao, cart);
            return;
         }

         List<MealSelection> meals = sharedCartDao.loadMealSelections(cart.getId());
         List<OrderLine> extras = sharedCartDao.loadExtraLines(cart.getId());
         if (meals.isEmpty() && extras.isEmpty()) {
            sendError(ctx, 400, "Add a meal or an item before placing the group order.");
            return;
         }
         if (!sharedCartDao.beginCheckout(cart.getId())) {
            SharedCart current = sharedCartDao.findVisibleByCode(code);
            if (current != null && SharedCartDao.STATUS_PLACED.equals(current.getStatus())) {
               sendSharedCart(ctx, sharedCartDao, current);
               return;
            }
            sendError(ctx, 400, "This shared cart is not open.");
            return;
         }

         try {
            SavedOrder order = orderDao.createPickupOrder(extras, meals, customer);
            sharedCartDao.markPlaced(cart.getId(), order.getOrderId());
         } catch (IllegalArgumentException e) {
            sharedCartDao.reopenCheckout(cart.getId());
            sendError(ctx, 400, e.getMessage());
            return;
         } catch (RuntimeException e) {
            sharedCartDao.reopenCheckout(cart.getId());
            throw e;
         }
         sendSharedCart(ctx, sharedCartDao, sharedCartDao.findVisibleByCode(code));
      } catch (Exception e) {
         sendError(ctx, 500, "Could not place the group order. Please try again.");
         System.err.println("Could not place the group order: " + e.getMessage());
      }
   }

   /**
    * Sends a JSON error reply.
    *
    * @param ctx Javalin request and response
    * @param status HTTP status code
    * @param message text for the {@code error} field, shown to the user
    */
   private static void sendError(Context ctx, int status, String message) {
      Map<String, String> error = new HashMap<String, String>();
      error.put("error", message);
      ctx.status(status).json(error);
   }

   /**
    * Sends the cart, its extra items, its meals, and the running subtotal before tax as
    * {@code {"cart", "items", "meals", "subtotal"}}, or a 404 when the code did not match a cart.
    *
    * @param ctx Javalin request and response
    * @param sharedCartDao loads items and meals
    * @param cart the cart to send, or null to send the 404
    */
   private static void sendSharedCart(Context ctx, SharedCartDao sharedCartDao, SharedCart cart) {
      if (cart == null) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", "That code did not match an open shared cart. Check it and try again.");
         ctx.status(404).json(error);
         return;
      }
      Map<String, Object> body = new HashMap<String, Object>();
      body.put("cart", cart);
      List<SharedCartItem> items = sharedCartDao.loadItems(cart.getId());
      List<SharedCartMeal> meals = sharedCartDao.loadMeals(cart.getId());
      body.put("items", items);
      body.put("meals", meals);
      body.put("subtotal", SharedCartDao.subtotal(items, meals));
      ctx.json(body);
   }

   /**
    * Requires a signed-in customer for a shared cart or pickup route.
    *
    * @param ctx Javalin request and response
    * @param authService checks the session token
    * @return the customer, or null after a 403 was sent because an employee called a customer route
    * @throws AuthException if the token is missing or invalid
    */
   private static Employee requireCustomer(Context ctx, AuthService authService)
      throws AuthException {
      Employee user = authService.requireUser(ctx.header("Authorization"));
      if (!"customer".equalsIgnoreCase(user.getRole())) {
         Map<String, String> error = new HashMap<String, String>();
         error.put("error", "Only a signed-in customer can use a shared cart.");
         ctx.status(403).json(error);
         return null;
      }
      return user;
   }

   /**
    * Turns the JSON {@code meals} list into meal selections.
    *
    * @param body parsed request body, may be null
    * @return the meals, empty when the body has none
    * @throws IllegalArgumentException if {@code meals} is not a list or a meal is malformed
    */
   private static List<MealSelection> readMeals(Map<?, ?> body) {
      Object rawMeals = body == null ? null : body.get("meals");
      List<MealSelection> meals = new ArrayList<MealSelection>();
      if (rawMeals == null) {
         return meals;
      }
      if (!(rawMeals instanceof List)) {
         throw new IllegalArgumentException("\"meals\" must be a list.");
      }

      for (Object rawMeal : (List<?>) rawMeals) {
         meals.add(readMeal(rawMeal));
      }
      return meals;
   }

   /**
    * Reads one meal: {@code {"sizeId": 2, "sideIds": [20], "entreeIds": [8, 17]}}. Counts and
    * categories are checked later by the DAO.
    *
    * @param rawMeal one parsed JSON object
    * @return the selection
    * @throws IllegalArgumentException if it is not an object or a field is missing or not numeric
    */
   private static MealSelection readMeal(Object rawMeal) {
      if (!(rawMeal instanceof Map)) {
         throw new IllegalArgumentException("Each meal needs a sizeId, sideIds, and entreeIds.");
      }
      Map<?, ?> meal = (Map<?, ?>) rawMeal;
      Object sizeId = meal.get("sizeId");
      if (!(sizeId instanceof Number)) {
         throw new IllegalArgumentException("Each meal needs a sizeId.");
      }
      return new MealSelection(
         ((Number) sizeId).intValue(),
         readIdList(meal.get("sideIds"), "sideIds"),
         readIdList(meal.get("entreeIds"), "entreeIds"));
   }

   /**
    * Reads a JSON list of menu item ids.
    *
    * @param raw parsed JSON value
    * @param label field name used in the error message
    * @return the ids in order
    * @throws IllegalArgumentException if it is not a list of numbers
    */
   private static List<Integer> readIdList(Object raw, String label) {
      if (!(raw instanceof List)) {
         throw new IllegalArgumentException("Each meal needs " + label + ".");
      }
      List<Integer> ids = new ArrayList<Integer>();
      for (Object value : (List<?>) raw) {
         if (!(value instanceof Number)) {
            throw new IllegalArgumentException(label + " must be menu item ids.");
         }
         ids.add(Integer.valueOf(((Number) value).intValue()));
      }
      return ids;
   }

   /**
    * Turns the JSON {@code items} list into extras (appetizers, drinks, a la carte sides).
    *
    * @param body parsed request body, may be null
    * @return one line per item, empty when the body has none
    * @throws IllegalArgumentException if {@code items} is not a list or an entry lacks a numeric
    *         {@code menuItemId} and {@code quantity}
    */
   private static List<OrderLine> readOrderLines(Map<?, ?> body) {
      Object rawItems = body == null ? null : body.get("items");
      List<OrderLine> lines = new ArrayList<OrderLine>();
      if (rawItems == null) {
         return lines;
      }
      if (!(rawItems instanceof List)) {
         throw new IllegalArgumentException("\"items\" must be a list.");
      }

      for (Object rawItem : (List<?>) rawItems) {
         if (!(rawItem instanceof Map)) {
            throw new IllegalArgumentException("Each item needs a menuItemId and quantity.");
         }
         Map<?, ?> item = (Map<?, ?>) rawItem;
         Object menuItemId = item.get("menuItemId");
         Object quantity = item.get("quantity");
         if (!(menuItemId instanceof Number) || !(quantity instanceof Number)) {
            throw new IllegalArgumentException("Each item needs a menuItemId and quantity.");
         }
         lines.add(new OrderLine(((Number) menuItemId).intValue(),
            ((Number) quantity).intValue()));
      }
      return lines;
   }

   /**
    * Reads the port Render assigns through {@code PORT}.
    *
    * @return the port number, or 8080 when the variable is not set
    * @throws NumberFormatException if {@code PORT} is not a number
    */
   private static int readPort() {
      String raw = System.getenv("PORT");
      if (raw == null || raw.isBlank()) {
         return 8080;
      }
      return Integer.parseInt(raw.trim());
   }

   /**
    * Reads an environment variable without null checks at every call.
    *
    * @param name variable name
    * @return the trimmed value, or an empty string when unset
    */
   private static String envOrEmpty(String name) {
      String value = System.getenv(name);
      return value == null ? "" : value.trim();
   }
}
