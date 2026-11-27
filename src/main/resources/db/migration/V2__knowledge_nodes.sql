-- Donde aterriza el conocimiento OKF que hoy vive en legalcase: mismas columnas que
-- `legal_knowledge_nodes` (legalcase V7), porque es la tabla que se muda.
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
    concept_id      VARCHAR(100) NOT NULL,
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

COMMENT ON COLUMN legal_bases.knowledge_nodes.source_key IS
    'Ruta del artefacto de origen relativa al bundle (p. ej. brains/derecho-policia-convivencia/maquinas-estado.yaml); clave idempotente del upsert de sincronizacion. Para un override de inspector lleva dentro la coordenada completa (oficina, instancia, inspector) y no tiene fichero detras: es lo que impide que el barrido del bundle lo pode.';
COMMENT ON COLUMN legal_bases.knowledge_nodes.workspace_type IS
    'Valor "oficina" del front-matter; centinela "global" para artefactos de brain o de rol sin oficina.';

CREATE INDEX IF NOT EXISTS idx_kn_brain_type ON legal_bases.knowledge_nodes (brain_id, concept_type);
CREATE INDEX IF NOT EXISTS idx_kn_source_key ON legal_bases.knowledge_nodes (source_key);
