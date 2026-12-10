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
 * <p>Las plantillas las escribe un abogado a mano, asi que un mismo campo aparece en mas de
 * una forma: {@code resuelve} es mapa con {@code comun}/{@code por_sentido} en los fallos y
 * lista suelta de ordenes en los autos, y el epigrafe viene suelto o por sentido del fallo.
 * Se aceptan las dos formas de cada uno en vez de forzar una sola.
 *
 * <p>Ninguna lectura casa a ciegas: una forma inesperada vacia ese campo y nada mas. Hasta
 * el 9 dic 2026 el cast fallaba, la excepcion se tragaba arriba y la plantilla entera salia
 * vacia con 200 — tres de las catorce del bundle llegaban en blanco al BFF.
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

    // Solo YAML ilegible llega aqui: las formas inesperadas las absorbe cada lectura.
    private Optional<StructuredTemplate> loadAndMap(String yaml) {
        try {
            return Optional.ofNullable(asMap(BundleYaml.reader().load(yaml)))
                    .filter(root -> !root.isEmpty())
                    .map(TemplateYamlParser::toTemplate);
        } catch (RuntimeException e) {
            log.warn("Plantilla YAML ilegible, se devuelve vacía: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static StructuredTemplate toTemplate(Map<String, Object> root) {
        Map<String, Object> structure = asMap(root.get("structure"));
        Map<String, Object> encabezado = asMap(structure.get("encabezado"));
        Object resuelve = structure.get("resuelve");

        return new StructuredTemplate(
                text(root.get("key")),
                text(root.get("document_type")),
                asList(root.get("slots")).stream()
                        .map(slot -> text(asMap(slot).get("key")))
                        .filter(key -> !key.isEmpty())
                        .toList(),
                new StructuredTemplate.Header(
                        text(encabezado.get("entidad")),
                        text(encabezado.get("titulo")),
                        text(encabezado.get("epigrafe")),
                        epigraphsBySentido(encabezado)),
                asList(structure.get("secciones")).stream()
                        .map(TemplateYamlParser::section)
                        .toList(),
                operativeClauses(resuelve instanceof List ? resuelve : asMap(resuelve).get("comun")),
                operativeClausesBySentido(asMap(resuelve).get("por_sentido")));
    }

    private static StructuredTemplate.Section section(Object raw) {
        Map<String, Object> seccion = asMap(raw);
        return new StructuredTemplate.Section(
                text(seccion.get("id")), text(seccion.get("titulo")),
                text(seccion.get("contenido")), text(seccion.get("redaccion")),
                Boolean.TRUE.equals(seccion.get("formulaico")));
    }

    /** Cada orden es un string suelto —frecuente por los anchors `&rnmc`— o un `{texto: ...}`. */
    private static List<String> operativeClauses(Object orders) {
        return asList(orders).stream()
                .map(order -> order instanceof Map ? text(asMap(order).get("texto")) : text(order))
                .filter(order -> !order.isEmpty())
                .toList();
    }

    private static Map<String, List<String>> operativeClausesBySentido(Object porSentido) {
        return bySentido(porSentido, value -> operativeClauses(value));
    }

    private static Map<String, String> epigraphsBySentido(Map<String, Object> encabezado) {
        return bySentido(encabezado.get("epigrafe_por_sentido"), TemplateYamlParser::text);
    }

    private static <T> Map<String, T> bySentido(Object raw, java.util.function.Function<Object, T> read) {
        return asMap(raw).entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey, entry -> read.apply(entry.getValue()),
                        (first, second) -> first, LinkedHashMap::new));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : Map.of();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asList(Object value) {
        return value instanceof List ? (List<Object>) value : List.of();
    }

    private static String text(Object value) {
        return Optional.ofNullable(value).map(Object::toString).map(String::trim).orElse("");
    }
}
