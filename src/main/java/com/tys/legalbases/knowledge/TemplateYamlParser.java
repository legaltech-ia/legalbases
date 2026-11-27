package com.tys.legalbases.knowledge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Lee el YAML de una plantilla OKF sin perder su estructura.
 *
 * <p>Llego de legalcase el 27 nov 2026 <b>sin un cambio de comportamiento</b>, porque una
 * mudanza que arregla no se puede medir. Trae su defecto conocido: lee
 * {@code encabezado.epigrafe}, y {@code fallo-querella.yaml} declara
 * {@code epigrafe_por_sentido}, asi que esa plantilla sale sin epigrafe. Es su propio
 * ticket (ver CLAUDE.md), no este.
 */
@Component
public class TemplateYamlParser {

    private static final Logger log = LoggerFactory.getLogger(TemplateYamlParser.class);

    public StructuredTemplate parse(String yaml) {
        return Optional.ofNullable(yaml)
                .filter(raw -> !raw.isBlank())
                .flatMap(this::loadAndMap)
                .orElseGet(StructuredTemplate::empty);
    }

    // Unparsable YAML and parsable-but-wrong-shaped YAML (e.g. "structure: texto" instead of a
    // map) both surface as RuntimeException here — hand-written templates, wrong shape is expected.
    @SuppressWarnings("unchecked")
    private Optional<StructuredTemplate> loadAndMap(String yaml) {
        try {
            return Optional.ofNullable((Map<String, Object>) BundleYaml.reader().load(yaml)).map(this::toTemplate);
        } catch (RuntimeException e) {
            log.warn("Plantilla YAML ilegible o con forma inválida, se devuelve vacía: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    private StructuredTemplate toTemplate(Map<String, Object> root) {
        Map<String, Object> structure = (Map<String, Object>) root.getOrDefault("structure", Map.of());
        Map<String, Object> encabezado = (Map<String, Object>) structure.getOrDefault("encabezado", Map.of());
        Map<String, Object> resuelve = (Map<String, Object>) structure.getOrDefault("resuelve", Map.of());

        return new StructuredTemplate(
                text(root.get("key")),
                text(root.get("document_type")),
                ((List<Map<String, Object>>) root.getOrDefault("slots", List.of())).stream()
                        .map(s -> text(s.get("key")))
                        .filter(k -> !k.isEmpty())
                        .toList(),
                new StructuredTemplate.Header(
                        text(encabezado.get("entidad")),
                        text(encabezado.get("titulo")),
                        text(encabezado.get("epigrafe"))),
                ((List<Map<String, Object>>) structure.getOrDefault("secciones", List.of())).stream()
                        .map(s -> new StructuredTemplate.Section(
                                text(s.get("id")), text(s.get("titulo")),
                                text(s.get("contenido")), text(s.get("redaccion")),
                                Boolean.TRUE.equals(s.get("formulaico"))))
                        .toList(),
                ((List<Map<String, Object>>) resuelve.getOrDefault("comun", List.of())).stream()
                        .map(o -> text(o.get("texto")))
                        .filter(t -> !t.isEmpty())
                        .toList(),
                operativeClausesBySentido(resuelve));
    }

    /**
     * `resuelve.por_sentido` en YAML: un mapa sentido -> lista de órdenes. Cada
     * orden es o bien un string suelto (frecuente por los anchors `&rnmc`/`*rnmc`
     * que comparten texto entre sentidos) o un mapa `{texto: ...}` como en
     * `comun`. Se aceptan las dos formas en vez de forzar una sola.
     */
    @SuppressWarnings("unchecked")
    private Map<String, List<String>> operativeClausesBySentido(Map<String, Object> resuelve) {
        Map<String, Object> porSentido = (Map<String, Object>) resuelve.getOrDefault("por_sentido", Map.of());
        return porSentido.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> ((List<Object>) e.getValue()).stream()
                                .map(o -> o instanceof Map ? text(((Map<?, ?>) o).get("texto")) : text(o))
                                .filter(t -> !t.isEmpty())
                                .toList(),
                        (a, b) -> a,
                        LinkedHashMap::new));
    }

    private static String text(Object value) {
        return Optional.ofNullable(value).map(Object::toString).map(String::trim).orElse("");
    }
}
