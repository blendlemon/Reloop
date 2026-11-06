CREATE TABLE usuario (
  id            BIGSERIAL PRIMARY KEY,
  nombre        VARCHAR(100) NOT NULL,
  email         VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  rol           VARCHAR(20)  NOT NULL CHECK (rol IN ('ADMIN', 'EMPLEADO')),
  activo        BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE vendedor (
  id               BIGSERIAL PRIMARY KEY,
  nombre           VARCHAR(100) NOT NULL,
  apellidos        VARCHAR(150) NOT NULL,
  tipo_documento   VARCHAR(10)  NOT NULL CHECK (tipo_documento IN ('DNI', 'NIE', 'PASAPORTE')),
  numero_documento VARCHAR(20)  NOT NULL UNIQUE,
  domicilio        VARCHAR(255) NOT NULL,
  telefono         VARCHAR(20),
  creado_en        TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE compra (
  id               BIGSERIAL PRIMARY KEY,
  fecha_hora       TIMESTAMP     NOT NULL,
  vendedor_id      BIGINT        NOT NULL REFERENCES vendedor (id),
  usuario_id       BIGINT        NOT NULL REFERENCES usuario (id),
  total            NUMERIC(10,2) NOT NULL,
  estado           VARCHAR(20)   NOT NULL CHECK (estado IN ('REGISTRADA', 'ANULADA')),
  motivo_anulacion VARCHAR(255)
);

CREATE TABLE articulo (
  id            BIGSERIAL PRIMARY KEY,
  compra_id     BIGINT        NOT NULL REFERENCES compra (id),
  descripcion   VARCHAR(255)  NOT NULL,
  categoria     VARCHAR(50)   NOT NULL,
  marca         VARCHAR(100),
  modelo        VARCHAR(100),
  numero_serie  VARCHAR(100),
  rasgos        VARCHAR(255),
  conservacion  VARCHAR(20)   NOT NULL CHECK (conservacion IN ('COMO_NUEVO', 'MUY_BUENO', 'BUENO', 'ACEPTABLE')),
  precio_compra NUMERIC(10,2) NOT NULL CHECK (precio_compra >= 0),
  precio_venta  NUMERIC(10,2) NOT NULL CHECK (precio_venta >= 0),
  estado        VARCHAR(20)   NOT NULL CHECK (estado IN ('EN_TIENDA', 'VENDIDO', 'RETIRADO', 'ANULADO')),
  fecha_alta    TIMESTAMP     NOT NULL,
  version       BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE entrada_libro (
  id            BIGSERIAL PRIMARY KEY,
  numero        BIGINT       NOT NULL UNIQUE,
  fecha_hora    TIMESTAMP    NOT NULL,
  articulo_id   BIGINT       NOT NULL UNIQUE REFERENCES articulo (id),
  anulada       BOOLEAN      NOT NULL DEFAULT FALSE,
  observaciones VARCHAR(1000)
);

CREATE TABLE venta (
  id               BIGSERIAL PRIMARY KEY,
  numero_ticket    VARCHAR(20)   NOT NULL UNIQUE,
  fecha_hora       TIMESTAMP     NOT NULL,
  usuario_id       BIGINT        NOT NULL REFERENCES usuario (id),
  metodo_pago      VARCHAR(20)   NOT NULL CHECK (metodo_pago IN ('EFECTIVO', 'TARJETA')),
  total            NUMERIC(10,2) NOT NULL,
  estado           VARCHAR(20)   NOT NULL CHECK (estado IN ('COMPLETADA', 'ANULADA')),
  motivo_anulacion VARCHAR(255)
);

CREATE TABLE linea_venta (
  id          BIGSERIAL PRIMARY KEY,
  venta_id    BIGINT        NOT NULL REFERENCES venta (id),
  articulo_id BIGINT        NOT NULL REFERENCES articulo (id),
  precio      NUMERIC(10,2) NOT NULL CHECK (precio >= 0)
);

CREATE TABLE devolucion (
  id             BIGSERIAL PRIMARY KEY,
  linea_venta_id BIGINT        NOT NULL UNIQUE REFERENCES linea_venta (id),
  fecha_hora     TIMESTAMP     NOT NULL,
  usuario_id     BIGINT        NOT NULL REFERENCES usuario (id),
  motivo         VARCHAR(255)  NOT NULL,
  importe        NUMERIC(10,2) NOT NULL,
  destino        VARCHAR(20)   NOT NULL CHECK (destino IN ('EN_TIENDA', 'RETIRADO'))
);

CREATE TABLE movimiento (
  id          BIGSERIAL PRIMARY KEY,
  articulo_id BIGINT       NOT NULL REFERENCES articulo (id),
  tipo        VARCHAR(30)  NOT NULL,
  fecha_hora  TIMESTAMP    NOT NULL,
  usuario_id  BIGINT       NOT NULL REFERENCES usuario (id),
  detalle     VARCHAR(500)
);

CREATE TABLE contador (
  nombre VARCHAR(30) PRIMARY KEY,
  valor  BIGINT      NOT NULL
);
INSERT INTO contador (nombre, valor) VALUES ('LIBRO', 0), ('TICKET', 0);

CREATE INDEX idx_articulo_estado    ON articulo (estado);
CREATE INDEX idx_movimiento_art     ON movimiento (articulo_id);
CREATE INDEX idx_linea_venta_art    ON linea_venta (articulo_id);
CREATE INDEX idx_entrada_libro_fecha ON entrada_libro (fecha_hora);