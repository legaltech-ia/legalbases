package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Qué documentos puede personalizar el despacho, leído del nodo del checklist de
 * configuración.
 *
 * <p>Esa lista ya estaba declarada en OKF —{@code professional-role/inspector-policia/checklists/
 * configuracion-despacho.yaml}, ítem {@code plantillas-personalizadas}— y es la que
 * pinta la pantalla de Ajustes. Hasta el 9 dic 2026 este servicio llevaba además su
 * propia copia en Java, con las mismas diez claves: un abogado que añadiera una al
 * YAML le cambiaba el rótulo al checklist sin que {@code /api/template-resolution}
 * resolviera la plantilla, y las dos mitades discrepaban sin que nada lo dijera.
 *
 * <p>Se lee por {@code source_key} y no por {@code concept_id} a propósito: ver el
 * javadoc del id en {@link KnowledgeNodeEntity}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class PersonalizableDocumentCatalog {

    static final String CHECKLIST_SOURCE_KEY = "professional-role/inspector-policia/checklists/configuracion-despacho.yaml";
    private static final String PERSONALIZABLE_ITEM_KEY = "plantillas-personalizadas";

    private final KnowledgeNodeRepository repository;

    /**
     * Vacío cuando el nodo no está sincronizado todavía o no declara el ítem. No se cachea
     * —ni el resultado ni la ausencia—: el servicio puede arrancar antes de que el bundle
     * esté montado, y la petición siguiente ya lo encuentra.
     */
    List<String> documentKeys() {
        return repository.findBySourceKey(CHECKLIST_SOURCE_KEY)
                .map(KnowledgeNodeEntity::getDocumentBody)
                .map(PersonalizableDocumentCatalog::parse)
                .filter(keys -> !keys.isEmpty())
                .orElseGet(this::noneDeclared);
    }

    private List<String> noneDeclared() {
        log.warn("El nodo '{}' no declara el item '{}': el despacho no vera ninguna plantilla "
                + "personalizable hasta que el bundle lo traiga", CHECKLIST_SOURCE_KEY, PERSONALIZABLE_ITEM_KEY);
        return List.of();
    }

    private static List<String> parse(String checklistYaml) {
        return items(checklistYaml).stream()
                .filter(item -> PERSONALIZABLE_ITEM_KEY.equals(item.get("key")))
                .map(item -> item.get("documentos"))
                .flatMap(documents -> strings(documents).stream())
                .toList();
    }

    private static List<Map<String, Object>> items(String checklistYaml) {
        try {
            return listAt(asMap(BundleYaml.reader().load(checklistYaml)), "items");
        } catch (RuntimeException malformed) {
            // Un YAML a medio escribir se contesta como «no declara nada», igual que en
            // CaseTypeCatalogService: reventar aqui deja Ajustes en blanco con un 500.
            log.warn("El nodo '{}' no se pudo leer: {}", CHECKLIST_SOURCE_KEY, malformed.getMessage());
            return List.of();
        }
    }

    private static List<String> strings(Object value) {
        return value instanceof List<?> list
                ? list.stream().flatMap(item -> Strings.firstNonBlank(String.valueOf(item)).stream()).toList()
                : List.of();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> listAt(Map<String, Object> root, String key) {
        return Optional.ofNullable(root.get(key))
                .filter(List.class::isInstance)
                .map(value -> (List<Map<String, Object>>) value)
                .orElseGet(List::of);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object loaded) {
        return Optional.ofNullable(loaded)
                .filter(Map.class::isInstance)
                .map(value -> (Map<String, Object>) value)
                .orElseGet(Map::of);
    }
}
