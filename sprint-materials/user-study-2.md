# User Study 2

Live Sprint 2 MVP: https://team-9-project-3-src.vercel.app/

Customer sign-in: https://team-9-project-3-src.vercel.app/customer/login

## Study Goals

- Learn whether a customer can sign in with Google, land on the menu, and tell **Browse**, **My cart**, and **Shared cart** apart without help.
- Learn whether a customer can build a Plate (one side and two entrees), read the subtotal, understand that a third entree is refused, and **Place pickup order** and recognize the confirmation.
- Learn whether a customer can create a shared cart and use the join code, or join an existing cart and add an item, and what they still expect before the group can submit one order.
- Learn which labels, meal rules, or shared-cart steps get in the way, so Sprint 3 group checkout and polish do not copy those problems.

### Session setup

Use the live app. The runner stays quiet unless the participant is stuck for about a minute, then notes that help was given.

Every session does the personal order. Shared cart is split so both sides of the Sprint 2 feature get watched:

- **Host sessions (A, C):** participant creates a shared cart, copies the code, and adds an item. The runner joins that code in a second browser and adds one item. The participant should see the other person’s line. Likert item 6 is N/A.
- **Join sessions (B, D):** before the session, the runner creates an open shared cart and has the code ready. The participant joins that code and adds an item. Likert item 5 is N/A.

Personal-order steps for every session, on `/menu` after customer Google sign-in:

1. Use Browse to find a size and entrees (pictures should be visible).
2. Build a Plate: one side and two entrees. Read the subtotal out loud.
3. Try to add a third entree. The app should refuse it.
4. Select **Place pickup order** and read the order number and subtotal.

Then the host or join steps above. Do not ask them to check out the shared cart. That is Sprint 3, and the point is to hear that they expect it.

## Questions Asked

### Likert-scale

Scale: Strongly disagree, Disagree, Neutral, Agree, Strongly agree (recorded as 1–5).

1. I could sign in as a customer and tell I was on the customer menu. — Strongly disagree, Disagree, Neutral, Agree, Strongly agree
2. I could tell Browse, My cart, and Shared cart apart. — Strongly disagree, Disagree, Neutral, Agree, Strongly agree
3. I could build a Plate and understand the subtotal and the meal limits. — Strongly disagree, Disagree, Neutral, Agree, Strongly agree
4. I could place a pickup order and tell that it went through. — Strongly disagree, Disagree, Neutral, Agree, Strongly agree
5. I could create a shared cart and tell what the join code is for. (Join sessions mark N/A.) — Strongly disagree, Disagree, Neutral, Agree, Strongly agree
6. I could join a shared cart with a code and add an item. (Host sessions mark N/A.) — Strongly disagree, Disagree, Neutral, Agree, Strongly agree
7. I could complete the tasks without wanting extra instructions on the screen. — Strongly disagree, Disagree, Neutral, Agree, Strongly agree

### Open-ended / interview

1. What did you think you were supposed to do on the first screen?
2. Where did you hesitate, and what were you looking for?
3. When you built the Plate or placed the pickup order, what was confusing?
4. How did you expect ordering with friends to work, and what was missing?
5. What is the one change that would have helped you most?

## Participant Results & Observations

Each person fills only their own session: ratings, a short note for each score, five quotes, and what you actually saw. Leave the other sessions as they are.

### Participant A — customer, host (session run by: Jack Berry)

- Date: 2026-11-29 · Task completed without help: partial
- Likert ratings:
  - 1: 5 — Found **Customer sign in**, used Google, landed on **Our Menu** and knew it was the customer side.
  - 2: 3 — Saw **Shared cart**, **My cart**, and **Browse**, but Shared cart sits above My cart, so they started there first and thought that was the personal bag.
  - 3: 4 — Built a Plate (Fried Rice + Orange Chicken + Beijing Beef). Subtotal made sense after the size price landed. The third-entree refuse message was clear once it appeared.
  - 4: 5 — Hit **Place pickup order**, read the order number and subtotal, and said that part felt finished.
  - 5: 4 — Created a shared cart and copied the code without help. Understood friends would type it. Still asked when the group submits.
  - 6: N/A — Host session.
  - 7: 3 — Wanted the personal cart higher, and a way to add shared items from the picture cards instead of only the dropdown.
- Notable quotes:
  - "Customer sign in with Google was obvious. I figured that was how I get into ordering."
  - "I hesitated because Shared cart is on top. I thought that was my bag until I scrolled to My cart."
  - "The Plate made sense once I picked the size first. Trying a third entree and getting blocked felt right, like the store."
  - "I expected me and a friend to add food to one cart and then one Place order for the table. Right now it just says no order has been placed yet."
  - "Put My cart above Shared cart, and let me add to the shared cart from the same picture buttons."
- Observed behavior (hesitations, errors, friction):
  - Signed in on the first try from `/customer/login`. Confirmed the page said customer, not employee.
  - Scrolled past Shared cart into Browse, tapped a size, then a side and two entrees into My cart. Read the subtotal. Tried a third entree; the refuse copy stopped them. No help needed for the personal order.
  - Placed pickup order successfully; confirmation with order id and subtotal appeared. Cleared personal cart after submit as expected.
  - Created shared cart, copied the six-character code. Runner joined in a second browser and added Egg Roll. Participant’s list refreshed and showed the other person’s line after a few seconds.
  - Brief help once: pointed at My cart after ~30 seconds of trying to treat Shared cart as the personal bag. No help on create/copy/join sync.
  - After the shared lines appeared, looked for a group Place order / checkout. Read “No order has been placed yet.” and asked if that was unfinished.

### Participant B — customer, join (session run by: Nevin Kalloor)

- Date: 2026-11-29 · Task completed without help: partial
- Likert ratings:
  - 1: 5 — Signed in with Google and was able to tell they were on customer login due to the menu.
  - 2: 2 — Saw Browse, My cart, and Shared cart, but was confused on how Browse connects to My cart versus Shared cart and started in the wrong spot.
  - 3: 4 — Made a plate and the subtotal was accurately read the subtotal accurately once the size was active, and stopped when the third-entree refusal message appeared.
  - 4: 4 — Clicked Place pickup order and read both the order ID and final subtotal, though they paused briefly when the cart emptied before noticing the confirmation card.
  - 5: N/A — Join session.
  - 6: 4 — Typed the 6-character join code provided by the host, joined the open shared cart, and added an item easily by identifying entries with the photos.
  - 7: 3 — The user preferred having a popup Wanted a prompt when tapping food items before picking a meal size, plus labels that separated personal ordering from the shared group cart.
- Notable quotes:
  - "At first I knew I was supposed to click the google sign in."
  - "I clicked on the items immediately and it did not add, but then I realized I had to start a plate for items to actually add."
  - "When I placed the order, my cart cleared so fast I almost missed the receipt box."
  - "Joining a cart worked as expected, it was similar to how group orders are made on door dash. Nothing seemed to be missing."
  - "One change that would have helped would be to let users tap on the items they want and it would automatically decide whether the order is a plate or bowl."
- Observed behavior (hesitations, errors, friction):
  - The google authorization was the best part of the interface as it allowed seamless sign in without need for unnecessary information.
  - The order of what buttons to click to make an order was slightly confusing for user at the beginning but easy to understand as making it.
  - Built a Plate with one side and two entrees and then could not add more items due to entree limit blocker, worked so that it would not break system.
  - Only some help was given when user questioned the order things were clicked, other than that the application was straight forward.

### Participant C — customer, host (session run by: Dishant Patel)

- Date: 2026-11-29 · Task completed without help: yes
- Likert ratings:
  - 1: 5 — Clicked **Customer sign in** with Google right away and recognized the customer menu immediately from the food photos.
  - 2: 4 — Spotted **Browse**, **My cart**, and **Shared cart**, though they briefly glanced at Shared cart before scrolling down to My cart.
  - 3: 5 — Built a Plate (Chow Mein + Honey Walnut Shrimp + Kung Pao Chicken), read the subtotal clearly, and understood the limit banner when trying a third entree.
  - 4: 5 — Clicked **Place pickup order** and read both the order confirmation number and final subtotal without any hesitation.
  - 5: 4 — Created a shared cart, copied the 6-character code, and added an item; immediately understood the code was for friends to join.
  - 6: N/A — Host session.
  - 7: 4 — Finished all tasks on their own, noting only that adding items to the shared cart felt separate from the main menu cards.
- Notable quotes:
  - "The customer login button was clear, so I knew right away I was signing in to order food rather than working a register."
  - "I paused for a second when creating the shared cart because I wasn't sure if I should add food from the picture cards or use the shared cart dropdown."
  - "Building the Plate was super straightforward—picking the size first made the subtotal make sense, and the warning stopped me right away on a third entree."
  - "I expected to see a 'Submit Group Order' button once my friend's item popped up on my screen, instead of just seeing the combined list."
  - "Letting us add items straight from the menu photos into either My cart or Shared cart, plus a group checkout button at the bottom."
- Observed behavior (hesitations, errors, friction):
  - Signed in smoothly via Google on the customer login screen and landed directly on `/menu`.
  - Browsed the item pictures, selected Plate size, added one side and two entrees to My cart, and read the subtotal out loud; attempted a third entree and stopped as soon as the refusal message appeared.
  - Selected **Place pickup order**, saw the confirmation message appear, and read the order number and subtotal accurately.
  - Created a shared cart, copied the join code, and added an item; watched the list auto-refresh and correctly pointed out the runner's added item a few seconds later.
  - No verbal or physical help was needed during either the personal order or the shared cart host flow, though they hovered over the bottom of the shared cart looking for a group submit button before stopping.

### Participant D — customer, join (session run by: Ayaan Budhwani)

- Date: 2026-11-29 · Task completed without help: yes
- Likert ratings:
  - 1: 5 — Successfully signed in using Google and immediately recognized the customer menu.
  - 2: 4 — Understood the difference between Browse, My cart, and Shared cart, but was initially confused by the placement of the shared cart.
  - 3: 5 — Built a Plate (Chow Mein + Orange Chicken + Beijing Beef), understood the subtotal, and recognized the warning when attempting to add a third entree.
  - 4: 5 — Successfully selected **Place pickup order** and recognized the order confirmation number and subtotal.
  - 5: N/A — Join session.
  - 6: 4 — Joined the existing shared cart using the provided code and successfully added an item, but initially expected to add items through the menu pictures.
  - 7: 4 — Completed all tasks independently but wanted clearer instructions for the shared cart.

- Notable quotes:
  - "I knew I was supposed to sign in with Google and start ordering food."
  - "I was a little confused about which cart I was supposed to use at first."
  - "Building the Plate was easy, and the confirmation made it clear that my order went through."
  - "I expected everyone to add their food and then have one person submit the entire order."
  - "It would be easier if I could add food to the shared cart directly from the menu pictures."

- Observed behavior (hesitations, errors, friction):
  - Signed in using Google without assistance and successfully reached the customer menu.
  - Selected a Plate, added one side and two entrees, and correctly identified the subtotal. Understood the warning when attempting to add a third entree.
  - Selected **Place pickup order** and successfully identified the order confirmation number and final subtotal.
  - Entered the provided shared cart code, joined the existing cart, and successfully added an item.
  - Initially looked at the menu pictures before locating the shared cart item selector.
  - Looked for a group checkout option after adding an item to the shared cart.
  - No assistance was required throughout the session.

Cross-session scoreboard (same 1–5 scale):

| Likert item | A | B | C | D |
|-------------|---|---|---|---|
| 1 Sign-in | 5 | 5 | 5 | 5 |
| 2 Browse / My cart / Shared cart | 3 | 2 | 4 | 4 |
| 3 Built a Plate | 4 | 4 | 5 | 5 |
| 4 Placed pickup order | 5 | 4 | 5 | 5 |
| 5 Created a shared cart | 4 | N/A | 4 | N/A |
| 6 Joined and added an item | N/A | 4 | N/A | 4 |
| 7 Enough on-screen guidance | 3 | 3 | 4 | 4 |

## Proposed Design Moves (prioritized)

| Priority | Proposed change | Evidence / justification | Sprint impact |
|----------|-----------------|--------------------------|---------------|
| 1 | Let the host place the shared cart as one pickup order, and show friends and the cashier that the group order went through | A looked for a group Place order after the other person’s line showed up (“one Place order for the table”; read “No order has been placed yet”). C hovered at the bottom of the shared cart for a Submit Group Order button. D looked for group checkout after joining (“one person submit the entire order”). B said joining itself was not missing anything, so the gap is checkout, not create/join. | #36 host submits one pickup order, #37 friends see it was placed, #39 cashier sees one group ticket. This is the Sprint 3 demo. |
| 2 | Add shared-cart items from the same picture cards as Browse, not only a dropdown | A (score 7 = 3; “add to the shared cart from the same picture buttons”). C paused between the picture cards and the shared-cart dropdown, and asked to add from the menu photos. D looked at the pictures first, then found the selector (score 6 = 4; “add food to the shared cart directly from the menu pictures”). | #42, a 1-point menu polish on the existing shared-cart screen. Does not replace #35 (meals, prices, subtotal, remove). |
| 3 | Put My cart above Shared cart so the personal bag is the first cart on the page | A (score 2 = 3) treated Shared cart as their bag because it sits on top and needed a pointer to My cart. B (score 2 = 2) started in the wrong spot and was unsure how Browse connects to the two carts. D (score 2 = 4) was confused which cart to use because of placement. C glanced at Shared cart before My cart (score 4). | Same #42 change: reorder the two sections. Personal ordering already works (scores 4–5 on Plate and pickup). |

Sprint 3 backlog after these moves: issues #35–#42 (26 points; Sprint 2 finished 28). Owners: Jack #36+#40, Nevin #35+#42, Dishant #39+#41, Ayaan #37+#38. Group checkout of one shared cart stays the novel-feature outcome (#36).
