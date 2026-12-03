# Backend: what every file does

The backend is a Spring Boot 3.5 app (Java 21) in `backend/`, organized as **MVC** with a service layer. Java code lives in `src/main/java/com/pizzalicious/`.

**One file per main class.** Each file holds one main class. Its subclasses, enums and small helpers are **nested** inside it, for example `Pizza.PizzaSize` or `Order.OrderStatus`. That keeps the backend at 29 files.

```text
com.pizzalicious
├── PizzaLiciousApplication.java
├── config/       AppConfig
├── model/        Money, Order, OrderItem, Pizza, Topping
│   └── entity/   OrderEntity, ReceiptEntity, ToppingEntity, UserEntity
├── view/         AuthDtos, OrderDtos
├── controller/   AuthController, MenuController, OrderController, KitchenController, GlobalExceptionHandler
├── service/      AuthService, OrderService, KitchenService, OrderMapper, ReceiptService, OrderEventHub
└── repository/   OrderRepository, OrderStatusHistoryRepository, ReceiptRepository, ToppingRepository, UserRepository
```

## How a request flows

Example: a customer presses **Checkout**.

1. `OrderController.checkout` receives `POST /api/orders/{id}/checkout` and calls `OrderService.checkout`.
2. `OrderService` loads the `OrderEntity`, but only if it belongs to this customer.
3. `OrderMapper.toDomain` turns the entity into a model `Order`.
4. `order.place(now)` runs the business rules: the order is not empty, and the status may move from `DRAFT` to `PLACED`.
5. `OrderMapper.copyState` writes the new status and totals back to the entity, and Hibernate saves it.
6. `ReceiptService` saves the receipt, and `OrderStatusRecorder` saves a history row. Both publish events.
7. After the transaction commits, `OrderEventHub` pushes the new status to the kitchen board and the customer, and `ReceiptFileListener` writes the `.txt` file.
8. The controller returns an `OrderResponse` (view) as JSON.

**The rule of thumb:** `model/` decides, `service/` coordinates, `model/entity/` stores, `controller/` talks HTTP and `view/` is the JSON shape.

## Contents

- [Project files](#project-files)
- [PizzaLiciousApplication.java](#pizzaliciousapplicationjava)
- [config](#config)
- [model](#model)
- [model/entity](#modelentity)
- [view](#view)
- [controller](#controller)
- [service](#service)
- [repository](#repository)
- [Resources](#resources)
- [Tests](#tests)

## Project files

| File | What it does |
| --- | --- |
| `backend/pom.xml` | Maven build. Dependencies: Spring Web, Data JPA, Security, Validation, Actuator, Flyway with the PostgreSQL driver, springdoc (Swagger UI); for tests, Testcontainers and Spring Security Test. |
| `backend/Dockerfile` | Two-stage image: builds the jar with Maven, then runs it on a slim Java 21 JRE. Creates `/app/receipts` for receipt files. |
| `backend/.dockerignore` | Keeps `target/` and IDE files out of the Docker build. |

## PizzaLiciousApplication.java

**Purpose:** starts the app. `@SpringBootApplication` turns on component scanning for everything under `com.pizzalicious`, and `@ConfigurationPropertiesScan` picks up `AppConfig.AppProperties`.

---

## config

### `config/AppConfig.java`

**Purpose:** all Spring setup in one place: settings, security, CSRF, the kitchen account and Swagger.

**`AppConfig` itself** creates two beans:
- a `Clock` in the shop's time zone, so "now" is always shop time and tests can swap in a fixed clock
- the `ReceiptFileWriter` pointed at the receipts folder

It also turns on `@EnableScheduling`, which the live-update heartbeat needs.

**Nested classes:**

| Class | What it does |
| --- | --- |
| `AppProperties` | A record with typed access to the `app:` block of `application.yml`: `receiptsDir`, `timeZone`, `promoCodes` (code → percent) and `employee` (email, password, name). Its constructor fails fast if a setting is missing, and it gives helpers `receiptsPath()` and `zoneId()`. |
| `SecurityConfig` | The security rules (`SecurityFilterChain`). Public: login, register, `GET /csrf`, the menu, health check and Swagger. `/api/kitchen/**` needs role `EMPLOYEE`, `/api/orders/**` needs `CUSTOMER`, and everything else needs a login. An anonymous request gets **401** instead of a redirect to a login page. Form login and basic auth are off. `/api/auth/logout` ends the session and returns 204. Also defines the bcrypt `PasswordEncoder` and the `AuthenticationManager` that checks email and password against the database. |
| `SpaCsrfTokenRequestHandler` | CSRF protection for a single-page app. Spring puts the token in a readable `XSRF-TOKEN` cookie; the React app copies it into the `X-XSRF-TOKEN` header on every POST, PATCH or DELETE. Another site can't read the cookie, so it can't forge the header. |
| `EmployeeAccountInitializer` | Runs at startup (`ApplicationRunner`). Creates the kitchen employee account from the settings if it doesn't exist yet, because employees can't register themselves. |
| `OpenApiConfig` | Swagger UI at `/swagger-ui.html`, with two groups: the customer API and the kitchen API. |

---

## model

The **model**: business rules and prices in plain Java. There is no Spring or database code here, so every rule can be unit tested without starting the app.

### `model/Money.java`

**Purpose:** one place for money rules. Every amount is a `BigDecimal` with 2 decimals, rounded half-up. `BigDecimal` avoids the rounding errors of `double`.

| Method | What it does |
| --- | --- |
| `of("12.50")` | Creates an amount. |
| `normalize(amount)` | Rounds to 2 decimals. |
| `format(amount)` | Formats for the receipt, for example `$12.50`. |
| `ZERO` | `0.00`. |

### `model/OrderItem.java`

**Purpose:** the base class of everything you can put in an order. It is abstract, so it can't be created directly; each subclass says what it is and what it costs.

**Abstract methods every item implements:** `getType()`, `getName()`, `getDetails()` (lines shown under the item on screen and on the receipt), and `getPrice()`. `Order` calls `getPrice()` on every item without knowing which kind it is (**polymorphism**).

**Nested classes:**

| Class | What it does |
| --- | --- |
| `ItemType` | Enum `PIZZA`, `DRINK`, `GARLIC_KNOTS`. Sent to the frontend and used as the database discriminator. |
| `Drink` | A drink: `DrinkSize` + `DrinkFlavor`, both required. Name is "Large Cola"; price comes from the size. |
| `DrinkSize` | Enum with display name and price: $2.00 / $2.50 / $3.00. |
| `DrinkFlavor` | Enum: Cola, Diet Cola, Lemonade, Iced Tea, Root Beer. |
| `GarlicKnots` | Garlic knots with a quantity of at least 1. Price is quantity × $1.50. |

`Pizza` is also an `OrderItem`, but it has its own file.

### `model/Pizza.java`

**Purpose:** a pizza and everything about it: size, crust, stuffed crust and toppings, plus the price.

**Fields:** `size`, `crust`, `stuffedCrust`, and a list of `PizzaTopping`.

**Key methods:**

| Method | What it does |
| --- | --- |
| `getPrice()` | Crust price for the size + every topping's price for that size + stuffed crust if chosen. Each topping prices itself, so `Pizza` doesn't need to know topping prices. |
| `addTopping(topping, extra)` | Adds a topping. The same topping twice is rejected ("mark it as extra instead"). |
| `removeTopping(name)`, `setExtra(name, extra)` | Change one topping. |
| `replaceToppings(list)` | Swaps the whole topping list, **all or nothing**: if one topping is invalid, the old list is put back. |
| `getToppings(category)` | Toppings of one category, used for the detail lines. |
| `getDetails()` | For example `Large 16", Thick crust, stuffed crust` and `Meats: pepperoni (extra)`. |
| `builder()` | Starts a `Builder`. The constructor is `protected`, so a custom pizza can only be made through the builder or a subclass. |

**Nested classes:**

| Class | What it does |
| --- | --- |
| `Builder` | **Builder pattern.** Builds a pizza step by step (`size()`, `crust()`, `topping()`, `stuffedCrust()`) like the "Add Pizza" screen. `build()` checks that size and crust were chosen. |
| `PizzaSize` | Enum `PERSONAL` 8", `MEDIUM` 12", `LARGE` 16", with crust price ($8.50 / $12.00 / $16.50) and stuffed-crust price ($2 / $3 / $4). |
| `CrustType` | Enum `THIN`, `REGULAR`, `THICK`, `CAULIFLOWER`. All crusts cost the same; only the size matters. |
| `PizzaTopping` | Record: a `Topping` + `extra` flag. Calculates its price for a size and its label, such as "pepperoni (extra)". |
| `SignaturePizza` | Abstract base for ready-made pizzas. Adds a `key` (used in the API, such as `margherita`) and a display name. It extends `Pizza`, so a customer can still customize it. |
| `Margherita` | Medium, regular crust: mozzarella, tomatoes, basil, marinara, olive oil. |
| `Veggie` | Personal, regular crust: bell peppers, spinach, olives, onions, marinara, mozzarella. |
| `SignaturePizzaFactory` | **Factory pattern.** `create("margherita")` returns a new pizza; `all()` lists every signature pizza for the menu. It's the only place that knows the recipes. |

### `model/Topping.java`

**Purpose:** what a topping is and how much it costs.

**`Topping`** is abstract: a name, a category, and `priceFor(size, extra)`. Two toppings are equal if their names match.

**Nested classes:**

| Class | What it does |
| --- | --- |
| `ToppingCategory` | Enum `MEAT`, `CHEESE`, `REGULAR`, `SAUCE`, `SIDE`. |
| `PremiumTopping` | **Template Method pattern.** `priceFor` is `final` and always "base price + extra price if extra"; subclasses only supply the two price tables. |
| `Meat` | $1 / $2 / $3 per size, extra +$0.50 / $1.00 / $1.50. |
| `Cheese` | $0.75 / $1.50 / $2.25, extra +$0.30 / $0.60 / $0.90. |
| `IncludedTopping` | Free toppings: `priceFor` always returns $0, even as extra. |
| `RegularTopping` | Free vegetables and extras: onions, mushrooms, bell peppers, olives, tomatoes, spinach, basil, pineapple, anchovies. |
| `Sauce` | Free sauces: marinara, alfredo, pesto, bbq, buffalo, olive oil. |
| `Side` | Free sides: red pepper, parmesan packet. |
| `ToppingCatalog` | Every topping the shop sells, created once. Meats: pepperoni, sausage, ham, bacon, chicken, meatball. Cheeses: mozzarella, parmesan, ricotta, goat cheese, feta. `find(name)` and `get(name)` look a topping up (case-insensitive); an unknown name is rejected. |

### `model/Order.java`

**Purpose:** one customer order and every rule about it: what's in it, what it costs, and which status changes are allowed.

**Fields:** `items` (pizzas, drinks, knots), `pricingRules` (promo codes), `state` (current status, starts as DRAFT) and `placedAt`.

**Key methods:**

| Method | What it does |
| --- | --- |
| `addItem`, `removeItem`, `applyPricingRule` | Change the order. They only work while it's a **draft**; afterwards they throw `InvalidOrderException`. |
| `getSubtotal()` | Sum of all item prices. |
| `getDiscount()` | Sum of all promo discounts, never more than the subtotal. |
| `getTotal()` | Subtotal minus discount. |
| `validateForCheckout()` | The order can't be empty, and an order without pizza must have a drink or garlic knots. |
| `place(now)` | Checkout: validates, moves to `PLACED`, records the time. |
| `advance()`, `cancel()` | Status changes, decided by the current state: `state = state.advance()`. |
| `restore(...)` | Rebuilds an order from database data. Used by `OrderMapper`. |

Lists are returned read-only, so outside code can't bypass the rules (**encapsulation**).

**Nested classes:**

| Class | What it does |
| --- | --- |
| `OrderStatus` | Enum `DRAFT`, `PLACED`, `PREPARING`, `BAKING`, `READY`, `COMPLETED`, `CANCELLED`. `toState()` returns the matching state object. |
| `OrderState` | **State pattern.** Interface for one status. By default every move (`place`, `advance`, `cancel`) throws, so each state only overrides the moves it allows. |
| `OrderStates` | One small class per status. Draft → Placed by checkout; Placed → Preparing → Baking → Ready → Completed by `advance`; only Placed and Preparing can be cancelled; Completed and Cancelled are final. |
| `IllegalStatusTransitionException` | Thrown for a move the state doesn't allow, such as cancelling a pizza that is already baking. Returned as **409**. |
| `InvalidOrderException` | Thrown when an order breaks a rule, such as checking out an empty order. Returned as **400**. |
| `PricingRule` | **Strategy pattern.** Interface for a discount: `getDescription()` and `discountFor(order)`. New kinds of discount don't change `Order`. |
| `PercentOffPromo` | A promo code that takes a percentage off the subtotal, for example `PIZZA10` = 10%. |

---

## model/entity

JPA entities: Java classes that map to database tables. They hold data only; the rules stay in `model/`. Hibernate reads and writes them.

### `model/entity/UserEntity.java`

**Purpose:** a row of the `users` table: `email` (unique), `passwordHash` (bcrypt, never the plain password), `name`, `role` and `createdAt`.

**Nested:** `Role`, an enum `CUSTOMER` or `EMPLOYEE`. Spring Security turns it into `ROLE_CUSTOMER` or `ROLE_EMPLOYEE`.

### `model/entity/OrderEntity.java`

**Purpose:** a row of the `orders` table: customer, status, subtotal, discount, total, promo code, created and placed times.

**Key parts:**
- `@Version version`: **optimistic locking.** Every save increments it. If two people change the same order, the second save fails instead of silently overwriting the first. The kitchen sends the version it saw, and a stale one gets 409.
- `items`: the order's lines, sorted by `position` and saved together with the order (cascade). Removing an item from the list deletes its row.

**Nested classes:**

| Class | What it does |
| --- | --- |
| `OrderItemEntity` | Abstract base for the `order_items` table. Uses **single-table inheritance**: pizzas, drinks and knots share one table, and the `item_type` column says which kind each row is. It mirrors the `OrderItem` class hierarchy. |
| `PizzaItemEntity` | Pizza row (`item_type = PIZZA`): size, crust, stuffed crust, signature key and its toppings, stored in the `pizza_toppings` table. |
| `DrinkItemEntity` | Drink row: size and flavor. |
| `GarlicKnotsItemEntity` | Garlic knots row: quantity. |
| `PizzaToppingValue` | One row of `pizza_toppings`: topping id + extra flag. Embedded in the pizza, so it has no id of its own. |
| `OrderStatusHistoryEntity` | A row of `order_status_history`: from status, to status, who changed it and when. The order status page shows the times from here. |

### `model/entity/ReceiptEntity.java`

**Purpose:** a row of the `receipts` table, written once at checkout and never changed: receipt number, file name, the receipt text, and a **JSONB snapshot**.

**Nested:** `ReceiptSnapshot`, a record of the order at checkout time (lines, discounts, subtotal, total), stored as JSON in PostgreSQL. The receipt stays correct even if prices change later.

### `model/entity/ToppingEntity.java`

**Purpose:** a row of the `toppings` table: name and category. Read only. It exists so `pizza_toppings` can reference toppings by id with a foreign key.

---

## view

The **view**: Java records that define the JSON the React apps send and receive. Validation annotations (`@NotNull`, `@Min`, `@Email` ...) reject bad input before it reaches a service.

### `view/AuthDtos.java`

| Record | What it is |
| --- | --- |
| `RegisterRequest` | `{email, password, name}`. Valid email; password 8–100 characters; name required. |
| `LoginRequest` | `{email, password}`. |
| `UserResponse` | `{id, email, name, role}`. Never includes the password hash. |

### `view/OrderDtos.java`

| Record | What it is |
| --- | --- |
| `AddPizzaRequest` | `{signature?, size, crust, stuffedCrust, toppings[]}`. With `signature`, starts from that signature pizza; `toppings` replaces the whole list. |
| `ToppingSelection` | `{name, extra}`. |
| `AddDrinkRequest` | `{size, flavor}`, both required. |
| `AddGarlicKnotsRequest` | `{quantity}` between 1 and 20. |
| `PromoCodeRequest` | `{code}`. |
| `OrderResponse` | The full order: id, status, version, customer name, items, subtotal, discounts, discount, total, promo code, times, receipt number, and the status history (detail view only). |
| `ItemResponse` | One line: id, type, name, details, price. |
| `DiscountResponse` | `{description, amount}`, such as "PIZZA10 (10% off)". |
| `StatusChangeResponse` | One history entry: from, to, changed by, changed at. |
| `MenuResponse` | The whole menu, with nested records for sizes, crusts, toppings (normal and extra price for every size), drinks and signature pizzas. |
| `StatusChangeRequest` | Kitchen request: `{action: ADVANCE or CANCEL, version}`. |
| `ReceiptResponse` | Receipt number, file name, time, text and snapshot. |

---

## controller

The **controllers** handle HTTP: read the request, call one service method, and return a view record. They contain no business rules. `@AuthenticationPrincipal` gives each method the logged-in user, so customer endpoints always work on that customer's own orders.

### `controller/AuthController.java`

`/api/auth`
- `GET /csrf`: sets the CSRF cookie. The app calls it once before the first POST.
- `POST /register`: creates a customer and logs them in (201).
- `POST /login`: logs in and returns the user.
- `GET /me`: returns the current user, or 401.

Logout is handled by Spring Security (see `SecurityConfig`).

### `controller/MenuController.java`

`GET /api/menu` (public). Builds the menu from the model classes (`PizzaSize`, `ToppingCatalog`, `SignaturePizzaFactory` ...), so the prices on the menu always match what an order costs.

### `controller/OrderController.java`

`/api/orders`, customers only:

| Endpoint | What it does |
| --- | --- |
| `POST /` | Start a new draft order (201). |
| `GET /mine` | My orders, newest first. |
| `GET /{id}` | One order with totals and history. |
| `POST /{id}/pizzas`, `/drinks`, `/garlic-knots` | Add an item. |
| `DELETE /{id}/items/{itemId}` | Remove an item. |
| `POST` / `DELETE /{id}/promo` | Apply or remove a promo code. |
| `POST /{id}/checkout` | Place the order and create the receipt. |
| `DELETE /{id}` | A draft is deleted (204); a placed order becomes CANCELLED (200). |
| `GET /{id}/receipt` | The receipt as JSON, or `?format=txt` to download the text file. |
| `GET /{id}/events` | Live status updates (Server-Sent Events) for this order. |

### `controller/KitchenController.java`

`/api/kitchen`, employees only:
- `GET /orders?status=`: the queue, oldest first. Default: placed, preparing, baking, ready.
- `GET /orders/{id}`: one order.
- `PATCH /orders/{id}/status`: `{action, version}` to advance or cancel. Returns 409 if the version is stale or the move isn't allowed.
- `GET /events`: live feed of new and changed orders for the board.

### `controller/GlobalExceptionHandler.java`

**Purpose:** turns exceptions into **RFC 9457 problem details**: JSON with `title`, `detail` and `status`. Controllers and services just throw; this class picks the HTTP status.

| Exception | Status |
| --- | --- |
| `NotFoundException` | 404 |
| `InvalidOrderException`, `IllegalArgumentException` | 400 |
| `IllegalStatusTransitionException` | 409 "Illegal status change" |
| `OptimisticLockingFailureException` | 409 "Order changed by someone else" |
| `EmailAlreadyUsedException` | 409 |
| `AuthenticationException` | 401 "Wrong email or password" |
| validation errors | 400, with an error for each field, which the frontend shows under the inputs |

---

## service

The use cases. Each public method runs in one database **transaction**: everything is saved, or nothing is.

### `service/AuthService.java`

**Purpose:** registration and login.

- `registerCustomer(request)`: lowercases the email, rejects duplicates, hashes the password with bcrypt and saves a `CUSTOMER`.
- `login(email, password, ...)`: checks the password through the `AuthenticationManager` and stores the login in the HTTP session. The session id is changed at login, which blocks **session fixation** attacks.

**Nested classes:**

| Class | What it does |
| --- | --- |
| `AppUserDetails` | The logged-in user as Spring Security sees it: id, email, name, role. Controllers receive it through `@AuthenticationPrincipal`. It clears the password hash from memory after login. |
| `AppUserDetailsService` | Loads a user by email from the database when someone logs in. |
| `EmailAlreadyUsedException` | Registering with an email that is taken (409). |

### `service/OrderService.java`

**Purpose:** every customer use case. Each one follows the same steps: load the order (only the customer's own; someone else's gets 404), turn it into a model `Order`, let the model apply the change, copy the result back, save, and return the JSON.

| Method | What it does |
| --- | --- |
| `create` | New draft order. |
| `mine`, `get` | Read orders. |
| `addPizza`, `addDrink`, `addGarlicKnots`, `removeItem` | Change items. The model rejects changes after checkout. |
| `applyPromo`, `removePromo` | Promo codes; an unknown code is a 400. |
| `checkout` | `order.place(now)`, then creates the receipt and records the status change. |
| `cancel` | Deletes a draft; cancels a placed order if its state allows it. |
| `receipt` | Returns the saved receipt. |

**Nested classes:**

| Class | What it does |
| --- | --- |
| `PizzaAssembler` | Turns an `AddPizzaRequest` into a model `Pizza`: starts from a signature pizza when a key is given and applies the changes, otherwise uses `Pizza.builder()`. |
| `PromoCodeService` | Looks up a promo code in the settings (case-insensitive) and returns a `PercentOffPromo`. |
| `OrderStatusRecorder` | Called on every status change, by customers and the kitchen alike: saves a history row and publishes an `OrderUpdatedEvent` for live updates. |
| `NotFoundException` | Order or item doesn't exist, or belongs to someone else (404). |

### `service/KitchenService.java`

**Purpose:** the kitchen use cases.

- `queue(statuses)`: active orders (placed, preparing, baking, ready), oldest first. Drafts are never shown to the kitchen.
- `get(id)`: one order with its history.
- `changeStatus(id, request, employeeId)`: first compares the `version` the employee saw with the current one. If someone else changed the order in between, it throws, which gives a **409**. Otherwise it calls `order.advance()` or `order.cancel()`, saves, and records the change.

### `service/OrderMapper.java`

**Purpose:** the translator between the database world and the model.

| Method | What it does |
| --- | --- |
| `toDomain(entity)` | `OrderEntity` → `Order`: rebuilds every item (pizza with its toppings, drink, knots) and the promo rule. |
| `toEntity(item)` | Model item → entity row, for saving a new item. |
| `copyState(order, entity)` | Writes status, totals and placed time back to the entity after the model changed it. |
| `toLocal`, `toInstant` | The database stores UTC; the model works in shop time. |

**Nested classes:**

| Class | What it does |
| --- | --- |
| `ToppingLookup` | Maps topping names to database ids and back. Loads the `toppings` table once and keeps it in memory, because the list never changes while the app runs. |
| `OrderResponseFactory` | Builds the `OrderResponse` JSON: items with their ids and prices, discounts, totals, version, receipt number, and the status history (detail view only). |

### `service/ReceiptService.java`

**Purpose:** receipts. A receipt is saved twice: in the database (the source of truth) and as a `.txt` file in `receipts/`.

`createFor(entity, order)` runs inside the checkout transaction. It creates the receipt number (`yyyyMMdd-HHmmss-<orderId>`), renders the text, saves a `ReceiptEntity` with the JSON snapshot, and publishes an `OrderPlacedEvent`. The order can't be placed without its receipt.

**Nested classes:**

| Class | What it does |
| --- | --- |
| `ReceiptFormatter` | Renders the receipt as 42-character-wide text: shop name, receipt number, time, numbered items with details and right-aligned prices, discounts, total. |
| `ReceiptFileNames` | File name from the placed time: `yyyyMMdd-HHmmss.txt`. |
| `ReceiptFileWriter` | Writes the file without ever overwriting: if the name is taken (two orders in the same second), it tries `-2`, `-3` and so on. |
| `ReceiptFileListener` | Runs **after the checkout transaction commits**, then writes the file. A rolled-back checkout therefore never leaves a file behind. If writing fails, it logs the error, and the receipt is still in the database. |

### `service/OrderEventHub.java`

**Purpose:** live updates with **Server-Sent Events** (SSE): one long HTTP connection per browser tab, over which the server pushes messages.

- `subscribeKitchen()` and `subscribeOrder(orderId)` open a connection and send a `connected` event.
- `onOrderUpdated(event)` runs **after commit**, so screens never show a change that was rolled back. It sends an `order` event to every kitchen board, and a `status` event to the customers watching that order.
- `heartbeat()` sends a ping every 25 seconds so proxies don't close idle connections. Dead connections are dropped.

**Nested records:**
- `OrderUpdatedEvent {orderId, status}`: published on every status change, and sent to the browser as JSON.
- `OrderPlacedEvent`: published at checkout with the receipt text, for `ReceiptFileListener`.

---

## repository

Spring Data interfaces. You only declare methods; Spring writes the SQL from the method names. For example, `findByCustomerIdOrderByCreatedAtDesc` becomes `WHERE customer_id = ? ORDER BY created_at DESC`.

| File | Methods |
| --- | --- |
| `UserRepository.java` | `findByEmail`, `existsByEmail`. |
| `OrderRepository.java` | `findByIdAndCustomerId` (a customer can only load their own orders), `findByCustomerIdOrderByCreatedAtDesc` (my orders), `findByStatusInOrderByPlacedAtAsc` (kitchen queue). |
| `OrderStatusHistoryRepository.java` | `findByOrderIdOrderByChangedAtAscIdAsc`: one order's history in time order. |
| `ReceiptRepository.java` | `findByOrderId`. |
| `ToppingRepository.java` | Only the built-in methods such as `findAll`. |

Every repository also inherits `save`, `findById`, `delete` and so on from `JpaRepository`.

## Resources

| File | What it does |
| --- | --- |
| `backend/src/main/resources/application.yml` | Settings. The database connection comes from env vars with local defaults. Hibernate only validates the schema, because Flyway owns it. The session cookie is HttpOnly and SameSite=Lax. `app:` holds the receipts folder, time zone (America/Los_Angeles), promo codes (`PIZZA10` 10%, `CAPSTONE` 15%) and the kitchen account. Swagger UI path, and Actuator exposes only health and info. |
| `backend/src/main/resources/db/migration/V1__create_schema.sql` | Creates all tables: `users`, `toppings`, `orders`, `order_items`, `pizza_toppings`, `order_status_history`, `receipts`, with checks, foreign keys and indexes. |
| `backend/src/main/resources/db/migration/V2__seed_toppings.sql` | Inserts every topping with its category: meats, cheeses, vegetables, sauces and sides. |

## Tests

Code lives in `backend/src/test/java/com/pizzalicious/`. 112 tests in total. Integration tests run against a real PostgreSQL in Docker (Testcontainers).

| File | What it tests |
| --- | --- |
| `TestcontainersConfiguration.java` | Starts a PostgreSQL 16 container and connects Spring to it. |
| `IntegrationTest.java` | Base class for API tests: full app with MockMvc, plus helpers to register a customer, log in the kitchen and send requests with CSRF. |
| `PizzaLiciousApplicationTests.java` | The app starts, the toppings are seeded, and the kitchen account is created on startup. |
| `controller/AuthIntegrationTest.java` | Registering logs you in as a customer; emails are unique and case-insensitive; field validation; a wrong password gets 401; anonymous users get 401; logout returns 204; the menu is public; customers can't use the kitchen API and employees can't place orders; a write without the CSRF token is rejected; `/csrf` sets the cookie. |
| `controller/MenuIntegrationTest.java` | The menu prices come from the domain classes. |
| `controller/OrderFlowIntegrationTest.java` | A full order from empty cart to receipt; an empty order can't be checked out; a drink-only order is allowed; a customized signature pizza survives a reload; removing items from a draft; a placed order can't be changed; cancelling a draft deletes it, cancelling a placed order keeps it as cancelled; customers can't see each other's orders; a drink needs size and flavor; bad pizza requests and unknown promo codes get 400. |
| `controller/KitchenIntegrationTest.java` | Placed orders show up in the queue but drafts don't; filtering by status; moving an order through every status with the history recorded; no cancelling once baking has started; a cancelled order can't be advanced; a status change needs an action and a version; a stale version (someone else changed the order first) is rejected with 409. |
| `model/PizzaTest.java` | The builder requires size and crust; the same topping twice and unknown toppings are rejected; removing toppings and marking them extra; replacing the whole topping list (all or nothing); grouping toppings by category; detail lines for the checkout screen. |
| `model/PizzaPricingTest.java` | Crust price by size (all crust types cost the same), meat and cheese with and without extra, free regular toppings, sauces and sides (even as extra), stuffed crust, a fully loaded large pizza, and the price following a size change. |
| `model/SignaturePizzaFactoryTest.java` | Margherita and Veggie match the spec recipes, signature pizzas can be customized, each call returns a fresh pizza, unknown keys are rejected, and `all()` lists every signature pizza. |
| `model/SidesPricingTest.java` | Drink price depends on size, drink names, garlic knots cost $1.50 each, and they need a quantity of at least one. |
| `model/OrderTest.java` | An empty order can't be placed; drink-only and knots-only orders are allowed; items keep the order they were added in; the total is the sum of the items; removing items while a draft; a placed order can't be changed; promo codes take a percentage off the subtotal; discounts never make the total negative; a restored order keeps its status. |
| `model/OrderStateTest.java` | The happy path from placed to completed; the kitchen can't advance a draft; an order can't be placed twice; cancelling works before baking but not once it's in the oven; final states go nowhere; every status maps to its own state. |
| `service/ReceiptTest.java` | File names follow the spec pattern; the receipt lists items, details, discount and total with right-aligned amounts; the file is named after the placed time; two orders in the same second don't overwrite each other. |
