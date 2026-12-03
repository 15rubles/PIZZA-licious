# Diagrams

Each diagram has a Mermaid source (`.mmd`, the one to edit) and two exports: `.svg` for Figma or zooming in, `.png` for slides.
To re-export after a change: `npx -p @mermaid-js/mermaid-cli mmdc -i docs/diagrams/erd.mmd -o docs/diagrams/erd.svg -b white`.

| Diagram | Shows | Files |
| --- | --- | --- |
| System architecture | Containers, ports, proxies, live updates | [mmd](diagrams/architecture.mmd) · [svg](diagrams/architecture.svg) · [png](diagrams/architecture.png) |
| Backend layers | MVC packages and what each one does | [mmd](diagrams/backend-layers.mmd) · [svg](diagrams/backend-layers.svg) · [png](diagrams/backend-layers.png) |
| Class diagram | Backend domain model (`com.pizzalicious.model`) | [mmd](diagrams/class-diagram.mmd) · [svg](diagrams/class-diagram.svg) · [png](diagrams/class-diagram.png) |
| Database (ERD) | Tables from the Flyway migration `V1__create_schema.sql` | [mmd](diagrams/erd.mmd) · [svg](diagrams/erd.svg) · [png](diagrams/erd.png) |
| Order states | Which status changes are allowed, and who makes them | [mmd](diagrams/order-states.mmd) · [svg](diagrams/order-states.svg) · [png](diagrams/order-states.png) |
| Order flow | Checkout through controller, service, mapper and model; kitchen update, live events and the 409 conflict | [mmd](diagrams/order-flow.mmd) · [svg](diagrams/order-flow.svg) · [png](diagrams/order-flow.png) |
| Frontend | Routes and pages of both React apps and the shared package | [mmd](diagrams/frontend.mmd) · [svg](diagrams/frontend.svg) · [png](diagrams/frontend.png) |

## System architecture

![System architecture](diagrams/architecture.svg)

## Backend layers

![Backend layers](diagrams/backend-layers.svg)

## Class diagram

![Class diagram](diagrams/class-diagram.svg)

## Database

![Database ERD](diagrams/erd.svg)

## Order states

![Order states](diagrams/order-states.svg)

## Order flow

![Order flow](diagrams/order-flow.svg)

## Frontend

![Frontend structure](diagrams/frontend.svg)

## Patterns used

| Pattern | Class | Why |
| --- | --- | --- |
| Builder | `Pizza.Builder` | Mirrors the step-by-step "Add Pizza" screen; `build()` validates |
| Factory | `SignaturePizzaFactory` | Single place that knows the signature recipes |
| State | `OrderState` + `OrderStates` | Each status decides its own legal moves; illegal ones throw |
| Strategy | `PricingRule` / `PercentOffPromo` | New discounts without touching `Order` or `Pizza` |
| Template method | `PremiumTopping.priceFor` | Fixed "base + extra" algorithm, subclasses supply price tables |
