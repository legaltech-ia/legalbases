-- Donde aterriza el conocimiento OKF que hoy vive en legalcase: mismas columnas que
-- `legal_knowledge_nodes`, porque es la tabla que se muda. Su forma viva es la de
-- legalcase V7 **mas V10**, que ensancho `concept_id` a 255; replicar solo V7 dejaba
-- la columna en 100 y hoy ya hay filas de 106.
--
-- La unicidad si cambia: alla era `concept_id` solo, aqui es el par
-- (workspace_type, concept_id). El bundle ya trae varias oficinas y todas tienen el
-- mismo concepto —cada una con su texto—, asi que el concepto solo no identifica fila.
--
-- No lleva columnas `instance_id` ni `inspector_id`: la coordenada del override vive
-- dentro de `source_key`, que es lo que leen `InspectorTemplateService` y la cascada de
-- plantillas. Una columna que nadie escribe seria una segunda fuente de verdad del
-- mismo dato.

CREATE TABLE IF NOT EXISTS legal_bases.knowledge_nodes (
    concept_id      VARCHAR(255) NOT NULL,
    title           VARCHAR(255) NOT NULL,
    concept_type    VARCHAR(50)  NOT NULL,
    brain_id        VARCHAR(100) NOT NULL,
    workspace_type  VARCHAR(100) NOT NULL,
    ia_enabled      BOOLEAN      NOT NULL DEFAULT FALSE,
    last_verified   DATE,
    version         VARCHAR(10),
    metadata_config JSONB        NOT NULL DEFAULT '{}'::jsonb,
    document_body   TEXT,
    links_to        JSONB        NOT NULL DEFAULT '[]'::jsonb,
    source_key      VARCHAR(500) NOT NULL,
    synced_at       TIMESTAMP    NOT NULL DEFAULT now(),
    PRIMARY KEY (workspace_type, concept_id)
);

COMMENT ON COLUMN legal_bases.knowledge_nodes.concept_id IS
    'Identificador declarado en el front-matter, o el slug de la ruta cuando no lo declara. 255 y no 100: el slug de una ruta de override real (workspaces/.../instancias/.../inspectores/.../formatos/...) pasa de 100 caracteres.';
COMMENT ON COLUMN legal_bases.knowledge_nodes.source_key IS
    'Ruta del artefacto de origen relativa al bundle (p. ej. brains/derecho-policia-convivencia/maquinas-estado.yaml); clave del upsert de sincronizacion. Para un override de inspector lleva dentro la coordenada completa (oficina, instancia, inspector) y no tiene fichero detras: es lo que impide que el barrido del bundle lo pode. CUIDADO: esa unicidad la sostiene la convencion de la ruta, no el esquema —la PK es el par (workspace_type, concept_id) y aqui solo hay indice—. Dos filas con el mismo source_key no fallan al escribirse: hacen que findBySourceKey lance IncorrectResultSizeDataAccessException al LEER, lejos de donde se podria diagnosticar.';
COMMENT ON COLUMN legal_bases.knowledge_nodes.workspace_type IS
    'Valor "oficina" del front-matter; centinela "global" para artefactos de brain o de rol sin oficina.';

CREATE INDEX IF NOT EXISTS idx_kn_brain_type ON legal_bases.knowledge_nodes (brain_id, concept_type);
CREATE INDEX IF NOT EXISTS idx_kn_source_key ON legal_bases.knowledge_nodes (source_key);
