# PIZZA-licious

[![CI](https://github.com/15rubles/PIZZA-licious/actions/workflows/ci.yml/badge.svg)](https://github.com/15rubles/PIZZA-licious/actions/workflows/ci.yml)

Point of sale system for PIZZA-licious, a custom pizza shop. Customers build and order pizzas online and follow their order live; kitchen staff see incoming orders and move them through preparation.

> Capstone 2: Spring Boot + PostgreSQL + two React apps, all in Docker.

## Features

- **Custom pizzas:** 3 sizes, 4 crusts, meats and cheeses (with extra portions), regular toppings, sauces, sides, stuffed crust
- **Signature pizzas** (Margherita, Veggie) that can be customized before ordering
- **Drinks and garlic knots**; an order without pizza must include one of them
- **Checkout** with promo codes, a receipt saved in the database and written to `receipts/yyyyMMdd-HHmmss.txt`
- **Accounts:** customers register and log in; employees use the kitchen API
- **Kitchen queue:** move orders PLACED → PREPARING → BAKING → READY → COMPLETED, with a full status history
- **Live updates** with Server-Sent Events, no page refresh
- **Safe concurrent edits:** two employees updating the same order get a clean 409 instead of a lost update

## Stack

- **Backend:** Java 21, Spring Boot 3.5, Spring Security (session cookies + CSRF), Spring Data JPA, Flyway, PostgreSQL 16
- **Tests:** JUnit 5, AssertJ, Testcontainers, MockMvc
- **Infra:** Docker Compose, GitHub Actions
- **Frontends:** React 19, TypeScript, Vite, React Router, TanStack Query, served by nginx; Vitest for unit tests

## Run it

Requires Docker.

```bash
docker compose up --build
```

| What | Where |
| --- | --- |
| Customer site | http://localhost:3000 |
| Kitchen board | http://kitchen.localhost:3001 |
| API | http://localhost:8080/api |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health | http://localhost:8080/actuator/health |
| Receipts | `./receipts` |
| Kitchen login (dev) | `kitchen@pizzalicious.local` / `kitchen-dev-password` |

Set `EMPLOYEE_EMAIL` and `EMPLOYEE_PASSWORD` to change the kitchen account. Promo codes for testing: `PIZZA10`, `CAPSTONE`.

**Why `kitchen.localhost`?** Browsers share cookies between ports of the same host, so if both apps ran on
`localhost`, signing in to the kitchen would sign the customer out in the same browser. `*.localhost` always points
to your own machine, and a different host name gives each app its own session. Handy for demoing both side by side.

### Development (hot reload)

```bash
docker compose up -d postgres            # database
cd backend && mvn spring-boot:run        # API on :8080 (Java 21)

cd frontend && npm install
npm run dev:customer                     # http://localhost:5173
npm run dev:kitchen                      # http://kitchen.localhost:5174
```

The Vite dev servers proxy `/api` to `localhost:8080`, just like nginx does in Docker.

## API overview

| Method | Path | Who |
| --- | --- | --- |
| GET | `/api/auth/csrf` | anyone (sets the `XSRF-TOKEN` cookie) |
| POST | `/api/auth/register`, `/api/auth/login`, `/api/auth/logout` | anyone |
| GET | `/api/auth/me` | logged in |
| GET | `/api/menu` | anyone |
| POST | `/api/orders` | customer |
| GET | `/api/orders/mine`, `/api/orders/{id}` | customer (own orders only) |
| POST | `/api/orders/{id}/pizzas`, `/drinks`, `/garlic-knots` | customer |
| DELETE | `/api/orders/{id}/items/{itemId}` | customer |
| POST / DELETE | `/api/orders/{id}/promo` | customer |
| POST | `/api/orders/{id}/checkout` | customer |
| DELETE | `/api/orders/{id}` | customer (deletes a draft, cancels a placed order) |
| GET | `/api/orders/{id}/receipt` (`?format=txt`) | customer |
| GET | `/api/orders/{id}/events` | customer (SSE) |
| GET | `/api/kitchen/orders` (`?status=`), `/api/kitchen/orders/{id}` | employee |
| PATCH | `/api/kitchen/orders/{id}/status` | employee |
| GET | `/api/kitchen/events` | employee (SSE) |

Every POST/PATCH/DELETE needs the `X-XSRF-TOKEN` header with the value of the `XSRF-TOKEN` cookie. Errors use one JSON shape (RFC 9457 problem details).

## Tests

```bash
cd backend && mvn verify                 # domain + integration tests (needs Docker)
cd frontend && npm test                  # frontend unit tests
cd frontend && npm run typecheck && npm run lint
```

CI runs all of these on every push, and also builds every Docker image.

- **Domain tests** are plain JUnit: no Spring, no database, run in milliseconds.
- **Integration tests** boot the app against a real Postgres in Docker (Testcontainers), so Docker must be running.

## Frontend

```
frontend/
├── shared/         @pizza/shared: API client (CSRF), types, auth hooks, live updates (SSE), styles
├── customer-web/   menu, pizza wizard, order + checkout, live order status, my orders
├── kitchen-web/    order board: one column per status, live updates, 409 handling
├── Dockerfile      one multi-stage build for both apps (--build-arg APP=...)
└── nginx.conf      serves the app and proxies /api (with SSE settings)
```

- **Two apps, one codebase for the plumbing.** The API client, auth and SSE hook live once in `shared/` (npm workspaces), so the apps only contain their own screens.
- **Prices come from the backend.** The wizard's live total uses the prices from `GET /api/menu`; the server recalculates the real price when the pizza is added.
- **Live updates:** both apps subscribe to Server-Sent Events and re-fetch when an order changes. If the connection drops, the kitchen board falls back to polling every 10 seconds.
- **Concurrent kitchen clicks:** each status change sends the order `version` the employee saw. A stale click gets a 409 and a friendly message, and the board refreshes.
- **Spec screens:** Home → `/`, Order → `/order`, Add Pizza → `/build` (7-step wizard), Add Drink / Garlic Knots → on the menu, Checkout → `/order`, then `/orders/:id` with the receipt.

## Design

See the [diagrams](docs/README.md): architecture, class diagram, database, order states, order flow and frontend.

The backend follows **MVC** with a service layer. Each file holds one main class; its subclasses, enums and small helpers are nested inside it, so the backend has 29 files. [Every file is explained here](docs/backend-files.md).

| Package | Role |
| --- | --- |
| `model/` | Business rules and prices in plain Java, using **Builder** (pizzas), **Factory** (signature pizzas), **State** (order status), **Strategy** (promo codes) and **Template Method** (topping prices) |
| `model/entity/` | JPA entities. Order items use **single-table inheritance**, mirroring the domain hierarchy |
| `view/` | Request and response records (the JSON the apps see) |
| `controller/` | REST controllers and the error handler |
| `service/` | Use cases: load an entity, turn it into a domain `Order`, let the domain decide, save the result |
| `repository/` | Spring Data repositories |
| `config/` | Security, settings, Swagger, startup data |

- Receipts are stored twice on purpose. The `receipts` row (a JSONB snapshot) is saved in the same transaction as the checkout. The `.txt` file is written **after commit** by an event listener, so a rolled-back checkout never leaves a file behind.
- Live updates are also sent only after commit, so screens never show a change that did not happen.

### Decisions not covered by the spec

- **Stuffed crust:** $2.00 / $3.00 / $4.00 for 8" / 12" / 16"
- **Drink flavors:** Cola, Diet Cola, Lemonade, Iced Tea, Root Beer
- **Parmesan side** is called "parmesan packet" so it doesn't clash with the parmesan cheese topping
- **Cancelling:** a draft is deleted (spec: "delete the order"); a placed order can be cancelled until it goes in the oven
- **Receipt number** is the file name plus the order id (`20261201-183005-42`), so it is unique even for two orders in the same second
