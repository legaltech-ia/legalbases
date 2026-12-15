-- El almacen de conceptos OKF, declarado por migracion y no por el arranque de un
-- servicio.
--
-- Hasta el 27 nov 2026 lo creaba el `initializeSchema(true)` del bean `vectorOkfConcepts`
-- de `legal`. Al dejar `legal` de buscar el OKF, ese bean se queda sin DDL y nadie crearia
-- la tabla: en un entorno nuevo el almacen se quedaria a cero y el unico aviso seria el
-- `log.error` del barrido. Dos servicios ejecutando este mismo DDL a la vez tampoco era
-- seguro en Postgres, y en la demo arrancan juntos.
--
-- Vive en `public` y no en `legal_bases`: es la forma que `PgVectorStore` asume y las
-- tablas de embeddings son terreno compartido de la plataforma. Flyway corre con
-- `search_path` en `legal_bases`, asi que todo va cualificado -- tambien el tipo, la
-- funcion del defecto y la clase de operadores del indice.
--
-- Idempotente a proposito: en la base en marcha la tabla ya existe con sus filas, y esta
-- migracion no puede tocar ni una.
--
-- La forma es la que `PgVectorStore` 1.1.7 crea, columna por columna. `hstore` no entra:
-- el almacen lo crea al inicializar pero esta tabla no lo usa.

CREATE EXTENSION IF NOT EXISTS vector SCHEMA public;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp" SCHEMA public;

CREATE TABLE IF NOT EXISTS public.okf_concepts_embeddings (
    id        uuid DEFAULT public.uuid_generate_v4() PRIMARY KEY,
    content   text,
    metadata  json,
    embedding public.vector(1024)
);

-- El nombre que PgVectorStore le da al indice de una tabla que no es la suya por
-- omision: `<tabla>_index`. Con otro nombre, un `initializeSchema(true)` futuro crearia
-- un segundo indice sobre la misma columna.
CREATE INDEX IF NOT EXISTS okf_concepts_embeddings_index
    ON public.okf_concepts_embeddings USING HNSW (embedding public.vector_cosine_ops);
