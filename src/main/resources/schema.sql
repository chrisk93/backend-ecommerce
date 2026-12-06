CREATE TABLE users (
    id_user   INT AUTO_INCREMENT PRIMARY KEY,
    name      VARCHAR(150) NOT NULL,
    email     VARCHAR(150) NOT NULL UNIQUE,
    password  VARCHAR(100) NOT NULL,          -- hash BCrypt (60 chars)
    phone     VARCHAR(30),
    address   TEXT,
    city      VARCHAR(100)
);

CREATE TABLE products (
    id_product   INT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(150)   NOT NULL,
    description  TEXT,
    price        DECIMAL(10,2)  NOT NULL CHECK (price >= 0),
    stock        INT            NOT NULL DEFAULT 0 CHECK (stock >= 0),
    image_url    VARCHAR(500),
    active       BOOLEAN        NOT NULL DEFAULT TRUE
);

CREATE TABLE orders (
    id_order    INT AUTO_INCREMENT PRIMARY KEY,
    id_user     INT            NOT NULL,
    date_order  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    state       VARCHAR(20)    NOT NULL,
    total       DECIMAL(10,2)  NOT NULL DEFAULT 0,
    CONSTRAINT fk_order_user FOREIGN KEY (id_user) REFERENCES users(id_user)
);

CREATE TABLE detail_order (
    id_detail   INT AUTO_INCREMENT PRIMARY KEY,
    id_order    INT            NOT NULL,
    id_product  INT            NOT NULL,
    quantity    INT            NOT NULL CHECK (quantity > 0),
    unit_price  DECIMAL(10,2)  NOT NULL,
    CONSTRAINT fk_detail_order   FOREIGN KEY (id_order)   REFERENCES orders(id_order) ON DELETE CASCADE,
    CONSTRAINT fk_detail_product FOREIGN KEY (id_product) REFERENCES products(id_product)
);

CREATE INDEX idx_orders_user       ON orders(id_user);
CREATE INDEX idx_detail_product    ON detail_order(id_product);
CREATE INDEX idx_products_name     ON products(name);
