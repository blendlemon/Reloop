-- El libro registro conserva los datos del vendedor tal como eran al hacer cada compra (regla L2).
-- Hasta ahora se leían del vendedor en el momento de consultar: si se mudaba, sus compras antiguas
-- pasaban a mostrar el domicilio nuevo. El teléfono no figura en el libro, así que no se copia.
ALTER TABLE entrada_libro
    ADD COLUMN vendedor_nombre           VARCHAR(100),
    ADD COLUMN vendedor_apellidos        VARCHAR(150),
    ADD COLUMN vendedor_tipo_documento   VARCHAR(10),
    ADD COLUMN vendedor_numero_documento VARCHAR(20),
    ADD COLUMN vendedor_domicilio        VARCHAR(255);

-- Las entradas que ya existen se rellenan con los datos actuales de su vendedor
UPDATE entrada_libro e
SET vendedor_nombre           = v.nombre,
    vendedor_apellidos        = v.apellidos,
    vendedor_tipo_documento   = v.tipo_documento,
    vendedor_numero_documento = v.numero_documento,
    vendedor_domicilio        = v.domicilio
FROM articulo a
JOIN compra c ON c.id = a.compra_id
JOIN vendedor v ON v.id = c.vendedor_id
WHERE a.id = e.articulo_id;

ALTER TABLE entrada_libro
    ALTER COLUMN vendedor_nombre SET NOT NULL,
    ALTER COLUMN vendedor_apellidos SET NOT NULL,
    ALTER COLUMN vendedor_tipo_documento SET NOT NULL,
    ALTER COLUMN vendedor_numero_documento SET NOT NULL,
    ALTER COLUMN vendedor_domicilio SET NOT NULL,
    ADD CONSTRAINT entrada_libro_vendedor_tipo_documento_check
        CHECK (vendedor_tipo_documento IN ('DNI', 'NIE', 'PASAPORTE'));

-- Historial de cambios de cada vendedor: nada se borra, tampoco sus datos anteriores
CREATE TABLE cambio_vendedor (
  id          BIGSERIAL PRIMARY KEY,
  vendedor_id BIGINT       NOT NULL REFERENCES vendedor (id),
  fecha_hora  TIMESTAMP    NOT NULL,
  usuario_id  BIGINT       NOT NULL REFERENCES usuario (id),
  tipo        VARCHAR(20)  NOT NULL CHECK (tipo IN ('ACTUALIZACION', 'CORRECCION')),
  detalle     VARCHAR(500) NOT NULL
);

CREATE INDEX idx_cambio_vendedor_vendedor ON cambio_vendedor (vendedor_id);
