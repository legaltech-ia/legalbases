package com.tys.legalbases.knowledge;

import com.tys.legalbases.knowledge.CaseTypeCatalogEntry.AdmissionRequirement;
import com.tys.legalbases.knowledge.CaseTypeCatalogEntry.CatalogField;
import com.tys.legalbases.knowledge.CaseTypeCatalogEntry.CatalogField.FieldType;
import com.tys.legalbases.knowledge.CaseTypeCatalogEntry.FilingMode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * El catálogo de tipologías de un cerebro, leído de sus dos YAML.
 *
 * <p>El reparto entre las tipologías que abren expediente y las que se adjuntan a
 * uno no es una clave del YAML: es la lista en que viene la entrada, porque
 * {@code tipologias.yaml} ya separa {@code tipologias} de
 * {@code tipologias_documentales}. Derivarlo evita una clave que puede
 * contradecir a la estructura que la contiene.
 */
@Component
public class CaseTypeCatalogParser {

    private static final Map<String, FieldType> FIELD_TYPES = Map.of(
            "parte", FieldType.PARTY,
            "texto", FieldType.TEXT,
            "texto_largo", FieldType.LONG_TEXT,
            "fecha", FieldType.DATE,
            "numero", FieldType.NUMBER);

    public List<CaseTypeCatalogEntry> parse(String typologiesYaml, String stateMachinesYaml) {
        Map<String, Object> typologies = load(typologiesYaml);
        Map<String, Object> machines = mapAt(load(stateMachinesYaml), "maquinas");
        Map<String, Object> citableArticles = mapAt(typologies, "articulos_citables");
        return Stream.concat(
                        entriesOf(typologies, "tipologias", FilingMode.CREATE, machines, citableArticles),
                        entriesOf(typologies, "tipologias_documentales", FilingMode.ATTACH, machines, citableArticles))
                .toList();
    }

    private Stream<CaseTypeCatalogEntry> entriesOf(Map<String, Object> root, String section, FilingMode filing,
                                                   Map<String, Object> machines, Map<String, Object> citableArticles) {
        return listAt(root, section).stream()
                .map(entry -> toEntry(entry, filing, machines, citableArticles));
    }

    private CaseTypeCatalogEntry toEntry(Map<String, Object> entry, FilingMode filing,
                                         Map<String, Object> machines, Map<String, Object> citableArticles) {
        String machineName = string(entry, "maquina_estados");
        Map<String, Object> machine = mapAt(machines, machineName);
        return new CaseTypeCatalogEntry(
                string(entry, "key"),
                string(entry, "label"),
                filing,
                machineName,
                string(machine, "estado_inicial"),
                List.copyOf(mapAt(machine, "estados").keySet()),
                string(citableArticles, string(entry, "articulo")),
                integer(entry, "termino_dias_habiles"),
                fieldsOf(entry),
                requirementsOf(entry, citableArticles));
    }

    private List<CatalogField> fieldsOf(Map<String, Object> entry) {
        return rawListAt(entry, "campos_radicacion").stream()
                .map(CaseTypeCatalogParser::toField)
                .toList();
    }

    /**
     * Los cerebros de civil, laboral y penal todavía declaran sus campos como una
     * lista de nombres desnudos; sin tolerarlo, su catálogo no se puede servir.
     */
    private static CatalogField toField(Object declared) {
        return asMap(declared)
                .map(field -> new CatalogField(
                        string(field, "key"),
                        string(field, "label"),
                        fieldType(string(field, "tipo")),
                        Boolean.TRUE.equals(field.get("obligatorio"))))
                .orElseGet(() -> new CatalogField(
                        String.valueOf(declared), String.valueOf(declared), FieldType.TEXT, false));
    }

    private List<AdmissionRequirement> requirementsOf(Map<String, Object> entry, Map<String, Object> citableArticles) {
        return listAt(entry, "requisitos_admision").stream()
                .map(requirement -> new AdmissionRequirement(
                        string(requirement, "key"),
                        string(requirement, "label"),
                        Optional.ofNullable(string(citableArticles, string(requirement, "articulo")))
                                .orElseGet(() -> string(requirement, "articulo"))))
                .toList();
    }

    // Un tipo que el cerebro no declare o que no conozcamos se trata como texto: el
    // formulario lo pinta igual y una tipología nueva no se queda sin renderizar.
    private static FieldType fieldType(String declared) {
        return FIELD_TYPES.getOrDefault(declared, FieldType.TEXT);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> load(String yaml) {
        return Optional.ofNullable(yaml)
                .map(text -> (Map<String, Object>) BundleYaml.reader().load(text))
                .orElseGet(Map::of);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapAt(Map<String, Object> root, String key) {
        return Optional.ofNullable(key)
                .map(root::get)
                .filter(Map.class::isInstance)
                .map(value -> (Map<String, Object>) value)
                .orElseGet(Map::of);
    }

    // Solo los elementos que son mapas: un nombre desnudo donde se espera una
    // entrada estructurada se ignora en vez de tumbar el catalogo entero.
    private static List<Map<String, Object>> listAt(Map<String, Object> root, String key) {
        return rawListAt(root, key).stream()
                .map(CaseTypeCatalogParser::asMap)
                .flatMap(Optional::stream)
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> rawListAt(Map<String, Object> root, String key) {
        return Optional.ofNullable(root.get(key))
                .filter(List.class::isInstance)
                .map(value -> (List<Object>) value)
                .orElseGet(List::of);
    }

    @SuppressWarnings("unchecked")
    private static Optional<Map<String, Object>> asMap(Object value) {
        return Optional.ofNullable(value)
                .filter(Map.class::isInstance)
                .map(map -> (Map<String, Object>) map);
    }

    private static String string(Map<String, Object> source, String key) {
        return Optional.ofNullable(key)
                .map(source::get)
                .map(String::valueOf)
                .orElse(null);
    }

    private static Integer integer(Map<String, Object> source, String key) {
        return Optional.ofNullable(source.get(key))
                .filter(Number.class::isInstance)
                .map(value -> ((Number) value).intValue())
                .orElse(null);
    }
}
