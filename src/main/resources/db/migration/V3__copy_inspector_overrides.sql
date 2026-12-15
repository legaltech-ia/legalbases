-- Copia los overrides de plantilla del inspector desde la tabla de legalcase.
--
-- ES UNA FOTO DE UN INSTANTE, NO LA AUTORIDAD. `InspectorTemplateController` sigue vivo en
-- legalcase, asi que todo override que un inspector guarde DESPUES de que esto corra queda
-- fuera de la copia. La copia se vuelve a ejecutar en el corte de la Tarea 5, antes de
-- reapuntar el escritor, y la compuerta comprueba alli que los recuentos cuadran. Nadie debe
-- leer este fichero y concluir que la copia ya esta resuelta.
--
-- Y OJO CON EL VERDE DE FLYWAY: si la guarda `to_regclass` de abajo salta —el esquema de
-- origen no existe—, esto no copia nada y Flyway la sella igual como aplicada con exito. Cero
-- overrides y ningun error no significa que no hubiera nada que copiar.
--
-- El resto de `knowledge_nodes` es un espejo del bundle y aqui se repuebla solo:
-- `KnowledgeGraphSyncService` lo reconstruye de los ficheros. Los overrides del
-- inspector NO: no tienen fichero detras —es justo lo que los salva del barrido— asi
-- que sin esta copia una resincronizacion los pierde EN SILENCIO y el despacho se
-- queda sin sus plantillas personalizadas sin que nada falle.
--
-- El selector es el mismo que reconoce `InspectorTemplateService.isInspectorOverride`,
-- en regex de Postgres. OJO con ensancharlo a `LIKE 'workspaces/%/instancias/%/inspectores/%'`:
-- eso captura cuatro ficheros del bundle que SI existen en disco (inspector.yaml y tres
-- README.md), y al sincronizar el bundle legalbases escribiria esas mismas filas otra vez
-- → dos filas con el mismo `source_key` → `findBySourceKey`, que devuelve `Optional` sobre
-- una columna sin unicidad, revienta AL LEER con IncorrectResultSizeDataAccessException.
-- `formatos/[^/]+/.+` —un segmento mas— es lo que los deja fuera.
--
-- No borra el origen: si hay que volver atras, las filas siguen en legalcase.
--
-- El esquema de origen solo existe donde corre la base compartida; en un contenedor de
-- prueba no esta, y entonces esto es un no-op en vez de un arranque roto.
DO $$
BEGIN
    IF to_regclass('oficina_inspeccion_convivencia_paz.legal_knowledge_nodes') IS NOT NULL THEN
        INSERT INTO legal_bases.knowledge_nodes (
            concept_id, title, concept_type, brain_id, workspace_type, ia_enabled,
            last_verified, version, metadata_config, document_body, links_to, source_key, synced_at)
        SELECT concept_id, title, concept_type, brain_id, workspace_type, ia_enabled,
               last_verified, version, metadata_config, document_body, links_to, source_key, synced_at
          FROM oficina_inspeccion_convivencia_paz.legal_knowledge_nodes
         WHERE source_key ~ '^workspaces/[^/]+/instancias/[^/]+/inspectores/[^/]+/formatos/[^/]+/.+'
        ON CONFLICT (workspace_type, concept_id) DO NOTHING;
    END IF;
END $$;
