-- Versión de las sesiones de cada usuario. Va dentro del token (claim «sv») y se comprueba en cada
-- petición: al desactivar al usuario o cambiar su contraseña sube, y todos sus tokens anteriores
-- dejan de valer al instante, aunque no hayan caducado.
ALTER TABLE usuario ADD COLUMN version_sesion INTEGER NOT NULL DEFAULT 0;
