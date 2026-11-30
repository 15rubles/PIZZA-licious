CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('CUSTOMER', 'EMPLOYEE')),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE toppings (
    id       BIGSERIAL PRIMARY KEY,
    name     VARCHAR(50) NOT NULL UNIQUE,
    category VARCHAR(20) NOT NULL CHECK (category IN ('MEAT', 'CHEESE', 'REGULAR', 'SAUCE', 'SIDE'))
);

CREATE TABLE orders (
    id          BIGSERIAL PRIMARY KEY,
    customer_id BIGINT REFERENCES users (id),
    status      VARCHAR(20)   NOT NULL CHECK (status IN
                    ('DRAFT', 'PLACED', 'PREPARING', 'BAKING', 'READY', 'COMPLETED', 'CANCELLED')),
    subtotal    NUMERIC(10, 2) NOT NULL DEFAULT 0,
    discount    NUMERIC(10, 2) NOT NULL DEFAULT 0,
    total       NUMERIC(10, 2) NOT NULL DEFAULT 0,
    promo_code  VARCHAR(50),
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    placed_at   TIMESTAMPTZ,
    version     BIGINT         NOT NULL DEFAULT 0
);

CREATE INDEX idx_orders_status ON orders (status);
CREATE INDEX idx_orders_customer ON orders (customer_id);

CREATE TABLE order_items (
    id             BIGSERIAL PRIMARY KEY,
    order_id       BIGINT      NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    item_type      VARCHAR(20) NOT NULL CHECK (item_type IN ('PIZZA', 'DRINK', 'GARLIC_KNOTS')),
    position       INT         NOT NULL,
    pizza_size     VARCHAR(20),
    crust          VARCHAR(20),
    stuffed_crust  BOOLEAN,
    signature_name VARCHAR(50),
    drink_size     VARCHAR(20),
    drink_flavor   VARCHAR(30),
    quantity       INT,
    UNIQUE (order_id, position)
);

CREATE TABLE pizza_toppings (
    order_item_id BIGINT  NOT NULL REFERENCES order_items (id) ON DELETE CASCADE,
    topping_id    BIGINT  NOT NULL REFERENCES toppings (id),
    extra         BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (order_item_id, topping_id)
);

CREATE TABLE order_status_history (
    id          BIGSERIAL PRIMARY KEY,
    order_id    BIGINT      NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    changed_by  BIGINT REFERENCES users (id),
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE receipts (
    id             BIGSERIAL PRIMARY KEY,
    order_id       BIGINT      NOT NULL UNIQUE REFERENCES orders (id),
    receipt_number VARCHAR(30) NOT NULL UNIQUE,
    file_name      VARCHAR(50) NOT NULL,
    snapshot       JSONB       NOT NULL,
    text_body      TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
