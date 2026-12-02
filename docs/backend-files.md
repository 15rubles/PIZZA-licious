# Backend: what every file does

The backend is a Spring Boot 3.5 app (Java 21) in `backend/`, organized as **MVC** with a service layer. Java code lives in `src/main/java/com/pizzalicious/`.

**One file per main class.** Each file holds one main class. Its subclasses, enums and small helpers are **nested** inside it, for example `Pizza.PizzaSize` or `Order.OrderStatus`. That keeps the backend at 29 files without changing any class or any logic.

**How a request flows:** a controller receives the HTTP request, a service loads the order entity from the database, `OrderMapper` turns it into a model `Order`, the model decides what is allowed and what it costs, and the mapper copies the result back to the entity before it is saved. The controller returns a view record as JSON.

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

## Project files

| File | What it does |
| --- | --- |
| `backend/pom.xml` | Maven build. Dependencies: Spring Web, Data JPA, Security, Validation, Actuator, Flyway with the PostgreSQL driver, springdoc (Swagger UI), and for tests Testcontainers and Spring Security Test. |
| `backend/Dockerfile` | Two-stage image: builds the jar with Maven, then runs it on a slim Java 21 JRE. Creates `/app/receipts` for receipt files. |
| `backend/.dockerignore` | Keeps `target/` and IDE files out of the Docker build. |

## Application

Entry point.

### `PizzaLiciousApplication.java`

| Class | What it does |
| --- | --- |
| `PizzaLiciousApplication` | Starts Spring Boot. `@ConfigurationPropertiesScan` makes it pick up `AppProperties`. |

## config

Spring setup: security, settings, Swagger and startup data.

### `config/AppConfig.java`

| Class | What it does |
| --- | --- |
| `AppConfig` | Creates a `Clock` in the shop's time zone (tests can use a fixed clock), the `ReceiptFileWriter` for the receipts folder, and turns on scheduling for the live-update heartbeat. |
| `AppConfig.AppProperties` | Typed access to the `app:` settings in `application.yml`: receipts folder, time zone, promo codes, and the kitchen account. |
| `AppConfig.SecurityConfig` | Security rules. Public: login, register, CSRF, menu, health check, Swagger. `/api/kitchen/**` needs `EMPLOYEE`, `/api/orders/**` needs `CUSTOMER`, everything else needs a login. Without a login the API returns 401 instead of redirecting to a login page. Form login and basic auth are off. Logout at `/api/auth/logout` returns 204. Passwords are hashed with bcrypt. |
| `AppConfig.SpaCsrfTokenRequestHandler` | CSRF protection that works with a React app: the token lives in a readable `XSRF-TOKEN` cookie and the app sends it back in the `X-XSRF-TOKEN` header on every write. |
| `AppConfig.EmployeeAccountInitializer` | At startup, creates the kitchen employee account from settings if it doesn't exist yet. Employees can't register themselves. |
| `AppConfig.OpenApiConfig` | Swagger UI at `/swagger-ui.html` with two groups: the customer API and the kitchen API. |

## model

The **model**: business rules and prices in plain Java, with no Spring or database code, so it is easy to unit test.

### `model/Money.java`

| Class | What it does |
| --- | --- |
| `Money` | Helpers for money: creates `BigDecimal` values, rounds to 2 decimals (half up) and formats as `$12.50`. |

### `model/OrderItem.java`

| Class | What it does |
| --- | --- |
| `OrderItem` | Abstract base of every order line. Each item gives its type, name, detail lines (shown on screen and on the receipt) and price (`getPrice()`). |
| `OrderItem.ItemType` | Enum: `PIZZA`, `DRINK`, `GARLIC_KNOTS`. Sent to the frontend and used as the database discriminator. |
| `OrderItem.Drink` | A drink: size + flavor. Price comes from the size. |
| `OrderItem.DrinkSize` | Enum of drink sizes with display names and prices ($2.00 / $2.50 / $3.00). |
| `OrderItem.DrinkFlavor` | Enum of drink flavors with display names. |
| `OrderItem.GarlicKnots` | Garlic knots with a quantity; price is quantity × $1.50. |

### `model/Pizza.java`

| Class | What it does |
| --- | --- |
| `Pizza` | A pizza: size, crust, stuffed crust and a list of toppings. Price = crust price for the size + stuffed crust (if chosen) + every topping's price. Has methods to add, remove and replace toppings and to set "extra". The nested `Pizza.Builder` builds a pizza step by step, like the Add Pizza screen, and `build()` checks that size and crust were chosen (**Builder pattern**). |
| `Pizza.PizzaSize` | Enum `PERSONAL` (8"), `MEDIUM` (12"), `LARGE` (16") with base crust prices ($8.50 / $12.00 / $16.50) and stuffed-crust prices ($2 / $3 / $4). |
| `Pizza.CrustType` | Enum `THIN`, `REGULAR`, `THICK`, `CAULIFLOWER` with display names. |
| `Pizza.PizzaTopping` | Record joining a `Topping` with an `extra` flag. Calculates its own price for a size and its label, such as "pepperoni (extra)". |
| `Pizza.SignaturePizza` | Abstract base for ready-made pizzas. Adds a `key` (used in the API) and a display name. It extends `Pizza`, so a signature pizza can still be customized. |
| `Pizza.Margherita` | Medium, regular crust: mozzarella, tomatoes, basil, marinara, olive oil. |
| `Pizza.Veggie` | Personal, regular crust: bell peppers, spinach, olives, onions, marinara, mozzarella. |
| `Pizza.SignaturePizzaFactory` | Creates a signature pizza from its key and lists all of them for the menu. The one place that knows the recipes (**Factory pattern**). |

### `model/Topping.java`

| Class | What it does |
| --- | --- |
| `Topping` | Abstract base: a name, a category and `priceFor(size, extra)`. Two toppings are equal if their names match. |
| `Topping.ToppingCategory` | Enum `MEAT`, `CHEESE`, `REGULAR`, `SAUCE`, `SIDE`. |
| `Topping.PremiumTopping` | Toppings that cost money. `priceFor` is fixed as "base price + extra price if extra"; subclasses only supply the two price tables (**Template Method pattern**). |
| `Topping.Meat` | Meat prices: $1 / $2 / $3 per size, extra $0.50 / $1.00 / $1.50. |
| `Topping.Cheese` | Cheese prices: $0.75 / $1.50 / $2.25, extra $0.30 / $0.60 / $0.90. |
| `Topping.IncludedTopping` | Toppings that are free, including when extra. |
| `Topping.RegularTopping` | Vegetables such as onions and mushrooms (free). |
| `Topping.Sauce` | Sauces such as marinara (free). |
| `Topping.Side` | Sides such as basil or olive oil (free). |
| `Topping.ToppingCatalog` | Every topping the shop sells, built once as Java objects. Finds a topping by name; an unknown name is rejected. |

### `model/Order.java`

| Class | What it does |
| --- | --- |
| `Order` | An order: items, promo rules, status and placed time. Calculates subtotal, discount and total. `validateForCheckout()` enforces the checkout rules, for example that the order is not empty. `place`, `advance` and `cancel` ask the current state what is allowed. Items can only be changed while the order is a draft. `restore(...)` rebuilds an order loaded from the database. |
| `Order.OrderStatus` | Enum `DRAFT`, `PLACED`, `PREPARING`, `BAKING`, `READY`, `COMPLETED`, `CANCELLED`. `toState()` returns the matching state object. |
| `Order.OrderState` | Interface for one status. By default every move (`place`, `advance`, `cancel`) throws, so each state only overrides the moves it allows (**State pattern**). |
| `Order.OrderStates` | One small class per status. Draft → Placed by checkout; Placed → Preparing → Baking → Ready → Completed by `advance`; only Placed and Preparing can be cancelled; Completed and Cancelled are final. |
| `Order.IllegalStatusTransitionException` | Thrown for a move the current state doesn't allow, such as cancelling a pizza that is already baking. Returned as 409. |
| `Order.InvalidOrderException` | Thrown when an order breaks a business rule, for example checking out an empty order. Returned as 400. |
| `Order.PricingRule` | Interface for a discount: a description and `discountFor(order)`. New kinds of discount can be added without changing `Order` (**Strategy pattern**). |
| `Order.PercentOffPromo` | A promo code that takes a percentage off the subtotal, for example `PIZZA10` = 10%. |

## model/entity

JPA entities: they mirror the database tables and hold data only; the rules stay in `model/`.

### `model/entity/UserEntity.java`

| Class | What it does |
| --- | --- |
| `UserEntity` | `users` table: email, password hash, name, role. |
| `UserEntity.Role` | Enum `CUSTOMER`, `EMPLOYEE`. |

### `model/entity/OrderEntity.java`

| Class | What it does |
| --- | --- |
| `OrderEntity` | `orders` table: customer, status, totals, promo code, created and placed times. Owns its items in order of position. `@Version` adds optimistic locking: if two people change the same order, the second save fails instead of silently overwriting. |
| `OrderEntity.OrderItemEntity` | Abstract base for `order_items`. Uses **single-table inheritance**: pizzas, drinks and knots share one table, and `item_type` says which kind a row is. |
| `OrderEntity.PizzaItemEntity` | Pizza row: size, crust, stuffed crust, signature key, and its toppings (stored in `pizza_toppings`). |
| `OrderEntity.DrinkItemEntity` | Drink row: size and flavor. |
| `OrderEntity.GarlicKnotsItemEntity` | Garlic knots row: quantity. |
| `OrderEntity.PizzaToppingValue` | One row of `pizza_toppings`: topping id + extra flag. Embedded in the pizza entity, so it has no id of its own. |
| `OrderEntity.OrderStatusHistoryEntity` | `order_status_history` table: every status change, with who made it and when. |

### `model/entity/ToppingEntity.java`

| Class | What it does |
| --- | --- |
| `ToppingEntity` | `toppings` table (read only): name and category. |

### `model/entity/ReceiptEntity.java`

| Class | What it does |
| --- | --- |
| `ReceiptEntity` | `receipts` table: receipt number, file name, a JSONB snapshot of the order at checkout, and the receipt text. |
| `ReceiptEntity.ReceiptSnapshot` | Record stored as JSONB: lines, discounts, subtotal and total at checkout time, so the receipt never changes even if prices change later. |

## view

The **view**: request and response records, which is the JSON the React apps send and receive.

### `view/AuthDtos.java`

| Class | What it does |
| --- | --- |
| `AuthDtos` | Request and response records: `RegisterRequest` (email, password 8–100 characters, name), `LoginRequest`, `UserResponse` (id, email, name, role). |

### `view/OrderDtos.java`

| Class | What it does |
| --- | --- |
| `OrderDtos` | Request and response records with validation: `AddPizzaRequest`, `ToppingSelection`, `AddDrinkRequest`, `AddGarlicKnotsRequest` (1–20), `PromoCodeRequest`, `OrderResponse`, `ItemResponse`, `DiscountResponse`, `StatusChangeResponse`. |
| `OrderDtos.MenuResponse` | Shape of the menu JSON: sizes with crust prices, crusts, toppings by category with normal and extra prices for every size, drinks, garlic knots price, and the signature pizzas with their price. |
| `OrderDtos.StatusChangeRequest` | Request body: `action` (`ADVANCE` or `CANCEL`) and `version`. |
| `OrderDtos.ReceiptResponse` | JSON for `GET /api/orders/{id}/receipt`: number, file name, time, text and snapshot. |

## controller

The **controllers**: they receive HTTP requests, call a service and return a view record.

### `controller/AuthController.java`

| Class | What it does |
| --- | --- |
| `AuthController` | `/api/auth`. `GET /csrf` sets the CSRF cookie; `POST /register` creates a customer and logs them in; `POST /login` logs in; `GET /me` returns the current user. Logout is handled by Spring Security in `SecurityConfig`. |

### `controller/MenuController.java`

| Class | What it does |
| --- | --- |
| `MenuController` | `GET /api/menu` (public). Builds the whole menu from the domain classes, so menu prices always match what an order costs. |

### `controller/OrderController.java`

| Class | What it does |
| --- | --- |
| `OrderController` | `/api/orders` for customers. Create a draft, list my orders, get one, add a pizza / drink / garlic knots, remove an item, apply or remove a promo code, checkout, cancel or delete, download the receipt (JSON or `.txt`), and `GET /{id}/events` for live status updates. |

### `controller/KitchenController.java`

| Class | What it does |
| --- | --- |
| `KitchenController` | `/api/kitchen` for employees. `GET /orders` lists the queue (all active orders, or filter by `?status=`); `GET /orders/{id}` returns one order; `PATCH /orders/{id}/status` advances or cancels an order; `GET /events` streams live updates for the board. |

### `controller/GlobalExceptionHandler.java`

| Class | What it does |
| --- | --- |
| `GlobalExceptionHandler` | Turns exceptions into **RFC 9457 problem details** (JSON with `title`, `detail`, `status`). Not found → 404; invalid order → 400; illegal status change → 409; version conflict → 409 "Order changed by someone else"; email taken → 409; bad login → 401; validation errors → 400 with an error for each field, which the frontend shows under the inputs. |

## service

Use cases: load data, let the model decide, save, and publish events.

### `service/AuthService.java`

| Class | What it does |
| --- | --- |
| `AuthService` | Registers customers: lowercases the email, rejects duplicates and hashes the password. Logs a user in and stores the login in the HTTP session. The session id is changed at login to block session fixation attacks. |
| `AuthService.AppUserDetails` | The logged-in user as Spring Security sees it: id, email, name, role. Gives the authority `ROLE_CUSTOMER` or `ROLE_EMPLOYEE`. Clears the password hash from memory after login. |
| `AuthService.AppUserDetailsService` | Loads a user from the database by email when someone logs in. |
| `AuthService.EmailAlreadyUsedException` | Thrown when registering with an email that is taken. Returned as 409. |

### `service/OrderService.java`

| Class | What it does |
| --- | --- |
| `OrderService` | The customer order use cases, each in one transaction: load the order (only the customer's own), let the domain `Order` apply the change, recalculate totals and save. Checkout places the order, records the status change and creates the receipt. Cancel deletes a draft and cancels a placed order. |
| `OrderService.PizzaAssembler` | Turns an "add pizza" request into a domain `Pizza`: starts from a signature pizza when a key is given (and applies any changes), otherwise uses the builder for a custom pizza. |
| `OrderService.PromoCodeService` | Looks up a promo code from the settings (case-insensitive) and returns its discount rule. |
| `OrderService.OrderStatusRecorder` | Called on every status change: saves a history row and publishes an `OrderUpdatedEvent` for the live updates. Must run inside the caller's transaction. |
| `OrderService.NotFoundException` | Thrown when an order doesn't exist or belongs to someone else. Returned as 404. |

### `service/KitchenService.java`

| Class | What it does |
| --- | --- |
| `KitchenService` | The kitchen use cases. Active orders are placed, preparing, baking and ready; drafts are never shown. A status change must include the order `version` the employee saw: if someone changed the order since then, it fails with 409 instead of overwriting their change. |

### `service/OrderMapper.java`

| Class | What it does |
| --- | --- |
| `OrderMapper` | Converts between the database world and the domain: entity → `Order` (`toDomain`), domain item → entity (`toEntity`), and `copyState` writes status, totals, promo code and placed time back to the entity. Also converts times between the shop's time zone and UTC. |
| `OrderMapper.ToppingLookup` | Maps topping names to their database ids and back. Loads the `toppings` table once and keeps it in memory, because the list never changes while the app runs. |
| `OrderMapper.OrderResponseFactory` | Builds the order JSON from the entity and the domain order: items with prices, discounts, totals, version, receipt number, and the status history (detailed view only). |

### `service/ReceiptService.java`

| Class | What it does |
| --- | --- |
| `ReceiptService` | At checkout, in the same transaction as the order: creates the receipt number (`yyyyMMdd-HHmmss-<orderId>`), renders the text, saves a `ReceiptEntity` with a JSON snapshot, and publishes `OrderPlacedEvent`. The order can't be saved without its receipt. |
| `ReceiptService.ReceiptFormatter` | Renders a receipt as fixed-width text: shop name, receipt number and date, each item with its details and price, discounts, and total. |
| `ReceiptService.ReceiptFileNames` | File name from the placed time: `yyyyMMdd-HHmmss.txt`. |
| `ReceiptService.ReceiptFileWriter` | Writes the file without overwriting: if `20261202-102837.txt` exists it tries `-2`, `-3` and so on. |
| `ReceiptService.ReceiptFileListener` | Runs only after the checkout transaction commits, then writes the `.txt` file. A rolled-back checkout therefore never leaves a file behind. If writing fails, it logs the error, and the receipt is still in the database. |

### `service/OrderEventHub.java`

| Class | What it does |
| --- | --- |
| `OrderEventHub` | Keeps the open **Server-Sent Events** connections: one list for kitchen boards and one per order for customers. After a transaction commits, each status change is sent to all kitchen boards (event `order`) and to the customers watching that order (event `status`). Sends a `connected` event on subscribe and a ping every 25 seconds so proxies don't close idle connections. |
| `OrderEventHub.OrderUpdatedEvent` | Event record `{orderId, status}`: published on every status change and sent to the browsers as JSON. |
| `OrderEventHub.OrderPlacedEvent` | Event published at checkout with the receipt text, so the receipt file is written after the transaction commits. |

## repository

Spring Data interfaces: Spring writes the SQL from the method names.

### `repository/UserRepository.java`

| Class | What it does |
| --- | --- |
| `UserRepository` | Find a user by email; check whether an email is taken. |

### `repository/OrderRepository.java`

| Class | What it does |
| --- | --- |
| `OrderRepository` | Find a customer's order by id (so customers can't open other people's orders), list a customer's orders newest first, and list orders by status oldest first for the kitchen. |

### `repository/OrderStatusHistoryRepository.java`

| Class | What it does |
| --- | --- |
| `OrderStatusHistoryRepository` | Status history of one order, in time order. |

### `repository/ReceiptRepository.java`

| Class | What it does |
| --- | --- |
| `ReceiptRepository` | Find the receipt of an order. |

### `repository/ToppingRepository.java`

| Class | What it does |
| --- | --- |
| `ToppingRepository` | Read all toppings. |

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
