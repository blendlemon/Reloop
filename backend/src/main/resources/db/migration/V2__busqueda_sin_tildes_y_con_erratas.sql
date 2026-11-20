-- Búsqueda del inventario que ignora tildes y mayúsculas y tolera erratas.
-- Las dos extensiones vienen con PostgreSQL (contrib): no hace falta otra imagen.
--   unaccent: quita tildes y diéresis («Cámara» → «Camara»)
--   pg_trgm:  parecido por trigramas («playstacion» se parece a «playstation»)
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- Texto normalizado: minúsculas y sin tildes. unaccent() no es IMMUTABLE porque depende de un
-- diccionario configurable; fijando el diccionario se puede declarar así y usar en un índice.
CREATE OR REPLACE FUNCTION reloop_normalizar(texto text)
    RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
AS $$ SELECT lower(public.unaccent('public.unaccent'::regdictionary, texto)) $$;

-- Texto en el que se busca un artículo: descripción, categoría, marca, modelo y número de serie
-- (con el esquema explícito: al crear el índice, PostgreSQL 17 ejecuta la función con un
-- search_path limitado a pg_catalog y no encontraría reloop_normalizar sin «public.»)
CREATE OR REPLACE FUNCTION reloop_texto_articulo(descripcion text, categoria text, marca text,
                                                 modelo text, numero_serie text)
    RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
AS $$ SELECT public.reloop_normalizar(concat_ws(' ', descripcion, categoria, marca, modelo, numero_serie)) $$;

-- Índice de trigramas: acelera «contiene» (LIKE '%…%') cuando el inventario crece
CREATE INDEX idx_articulo_busqueda ON articulo
    USING gin (reloop_texto_articulo(descripcion, categoria, marca, modelo, numero_serie) gin_trgm_ops);
