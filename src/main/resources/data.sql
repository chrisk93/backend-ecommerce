-- Carga inicial (design §3.4).
-- Los IDs no se insertan explícitamente: los asigna AUTO_INCREMENT en orden (1, 2, 3, ...),
-- así la secuencia queda alineada para los registros que se creen después por la API.

-- ---------------------------------------------------------------------------
-- users: 1 usuario. La contraseña se guarda solo como hash BCrypt.
-- ---------------------------------------------------------------------------
INSERT INTO users (name, email, password, phone, address, city) VALUES
('Ana Pérez', 'ana.perez@ejemplo.com', '$2a$10$7M.cUhe9IW6Qkw38AVxhouI9N90t6NDkqgULjL8Faod32KbxkJtTG',
 '+57 300 123 4567', 'Calle 10 # 20-30, apto 501', 'Bogotá');

-- ---------------------------------------------------------------------------
-- products: 12 productos (1-10 activos, 11-12 inactivos).
-- ---------------------------------------------------------------------------
INSERT INTO products (name, description, price, stock, image_url, active) VALUES
('Camiseta básica',             'Camiseta 100% algodón, cuello redondo, talla M.',         49900.00, 40, 'https://cdn.ejemplo.com/products/camiseta-basica.jpg',    TRUE),
('Jean clásico',                'Jean en denim azul de corte recto.',                       129900.00, 25, 'https://cdn.ejemplo.com/products/jean-clasico.jpg',      TRUE),
('Chaqueta impermeable',        'Chaqueta liviana impermeable con capucha.',                259900.00, 10, 'https://cdn.ejemplo.com/products/chaqueta.jpg',          TRUE),
('Zapatillas deportivas',       'Zapatillas para correr con suela amortiguada.',            219900.00, 18, 'https://cdn.ejemplo.com/products/zapatillas.jpg',        TRUE),
('Gorra bordada',               'Gorra de algodón con logo bordado y ajuste trasero.',       39900.00, 50, 'https://cdn.ejemplo.com/products/gorra.jpg',             TRUE),
('Medias deportivas (pack x3)', 'Pack de tres pares de medias deportivas transpirables.',    29900.00, 80, 'https://cdn.ejemplo.com/products/medias.jpg',            TRUE),
('Buzo con capucha',            'Buzo en algodón perchado con bolsillo canguro.',           149900.00, 22, 'https://cdn.ejemplo.com/products/buzo.jpg',              TRUE),
('Bermuda de lino',             'Bermuda fresca en lino con pretina elástica.',              89900.00, 30, 'https://cdn.ejemplo.com/products/bermuda.jpg',           TRUE),
('Correa de cuero',             'Correa de cuero genuino con hebilla metálica.',             69900.00, 35, 'https://cdn.ejemplo.com/products/correa.jpg',            TRUE),
('Morral urbano',               'Morral con compartimento acolchado para portátil.',        179900.00, 12, 'https://cdn.ejemplo.com/products/morral.jpg',            TRUE),
('Bufanda de lana',             'Bufanda tejida en lana merino.',                            59900.00,  0, 'https://cdn.ejemplo.com/products/bufanda.jpg',           FALSE),
('Gafas de sol clásicas',       'Gafas de sol con filtro UV400 y montura metálica.',         99900.00,  5, 'https://cdn.ejemplo.com/products/gafas.jpg',             FALSE);

-- ---------------------------------------------------------------------------
-- orders: 15 órdenes del usuario 1 (6 SHIPPED, 4 PAID, 3 PENDING, 2 CANCELLED).
-- El total se calcula al final a partir de los detalles.
-- ---------------------------------------------------------------------------
INSERT INTO orders (id_user, date_order, state, total) VALUES
(1, TIMESTAMP '2026-01-10 09:15:00', 'SHIPPED',   0),  -- 1
(1, TIMESTAMP '2026-01-25 14:40:00', 'SHIPPED',   0),  -- 2
(1, TIMESTAMP '2026-02-08 11:05:00', 'SHIPPED',   0),  -- 3
(1, TIMESTAMP '2026-02-20 18:30:00', 'SHIPPED',   0),  -- 4
(1, TIMESTAMP '2026-03-05 10:00:00', 'SHIPPED',   0),  -- 5
(1, TIMESTAMP '2026-03-18 16:20:00', 'SHIPPED',   0),  -- 6
(1, TIMESTAMP '2026-04-02 12:45:00', 'CANCELLED', 0),  -- 7
(1, TIMESTAMP '2026-04-15 09:50:00', 'PAID',      0),  -- 8
(1, TIMESTAMP '2026-05-01 15:10:00', 'PAID',      0),  -- 9
(1, TIMESTAMP '2026-05-20 19:25:00', 'PAID',      0),  -- 10
(1, TIMESTAMP '2026-06-11 08:35:00', 'PAID',      0),  -- 11
(1, TIMESTAMP '2026-07-03 13:00:00', 'CANCELLED', 0),  -- 12
(1, TIMESTAMP '2026-08-14 17:45:00', 'PENDING',   0),  -- 13
(1, TIMESTAMP '2026-09-09 10:30:00', 'PENDING',   0),  -- 14
(1, TIMESTAMP '2026-10-22 20:05:00', 'PENDING',   0);  -- 15

-- ---------------------------------------------------------------------------
-- detail_order: 34 filas. unit_price = precio del producto al momento de la compra.
-- Unidades vendidas sin contar órdenes canceladas:
--   Medias 14, Camiseta 11, Gorra 9, Zapatillas 7, Jean 5, resto <= 2.
-- La orden cancelada 7 tiene 20 chaquetas: si se contaran canceladas, la chaqueta
-- quedaría primera en el ranking.
-- ---------------------------------------------------------------------------
INSERT INTO detail_order (id_order, id_product, quantity, unit_price) VALUES
(1,  1,  2,  49900.00), (1,  6, 3,  29900.00),
(2,  4,  1, 219900.00), (2,  5, 2,  39900.00),
(3,  2,  1, 129900.00), (3,  1, 1,  49900.00), (3,  9, 1, 69900.00),
(4,  6,  4,  29900.00), (4,  5, 1,  39900.00),
(5,  4,  2, 219900.00), (5,  1, 2,  49900.00),
(6,  7,  1, 149900.00), (6, 12, 1,  99900.00),
(7,  3, 20, 259900.00),
(8,  6,  3,  29900.00), (8,  5, 2,  39900.00), (8,  1, 1, 49900.00),
(9,  2,  2, 129900.00), (9,  8, 1,  89900.00),
(10, 4,  2, 219900.00), (10, 10, 1, 179900.00),
(11, 1,  3,  49900.00), (11, 6, 2,  29900.00), (11, 5, 2, 39900.00),
(12, 2,  1, 129900.00), (12, 7, 2, 149900.00),
(13, 4,  2, 219900.00), (13, 5, 2,  39900.00), (13, 9, 1, 69900.00),
(14, 1,  2,  49900.00), (14, 6, 2,  29900.00),
(15, 2,  2, 129900.00), (15, 8, 1,  89900.00), (15, 3, 1, 259900.00);

-- ---------------------------------------------------------------------------
-- total de cada orden = suma de quantity * unit_price de sus detalles.
-- ---------------------------------------------------------------------------
UPDATE orders o
SET total = (SELECT SUM(d.quantity * d.unit_price) FROM detail_order d WHERE d.id_order = o.id_order);
