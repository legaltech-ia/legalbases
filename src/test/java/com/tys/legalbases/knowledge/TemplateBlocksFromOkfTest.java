package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Los bloques que el documento necesita y que el bundle declara: la tabla de datos, las
 * firmas, la parte resolutiva y el cierre.
 *
 * <p>Hasta el 9 dic 2026 el parser no leia ninguno. El abogado los escribia en el YAML y el
 * codigo los descartaba sin decir nada, que es la regla #1 al reves. El trinquete del final
 * es lo que impide que vuelva a pasar en silencio: cualquier clave nueva del bundle que
 * nadie lea y nadie haya declarado como no-llevada pone el test rojo con su nombre.
 */
class TemplateBlocksFromOkfTest {

    private static final Path PLANTILLAS =
            Path.of("..", "okf-bundles", "professional-role", "inspector-policia", "plantillas");

    private final TemplateYamlParser parser = new TemplateYamlParser();

    /** La tabla de datos: etiqueta y slot, con el valor literal y la condicion que algunas traen. */
    @Test
    void theDataTableArrivesWithItsLabelsAndSlots() {
        StructuredTemplate plantilla = parser.parse("""
                key: fallo-querella
                structure:
                  tabla_datos:
                    - { etiqueta: "FALLO No.", slot: numeroFallo }
                    - { etiqueta: "INMUEBLE", slot: inmuebleDireccion, condicion: "inmuebleDireccion != ''" }
                    - { etiqueta: "CLASE", valor: "VERBAL ABREVIADO" }
                """);

        assertThat(plantilla.dataTable()).hasSize(3);
        assertThat(plantilla.dataTable().get(0).label()).isEqualTo("FALLO No.");
        assertThat(plantilla.dataTable().get(0).slot()).isEqualTo("numeroFallo");
        assertThat(plantilla.dataTable().get(1).condition()).isEqualTo("inmuebleDireccion != ''");
        assertThat(plantilla.dataTable().get(2).value()).isEqualTo("VERBAL ABREVIADO");
    }

    /**
     * La firma viene como mapa suelto en los autos y como lista en el fallo de querella,
     * donde las dos partes firman como notificadas. Las dos formas llegan igual.
     */
    @Test
    void aSingleSignatureAndAListOfSignaturesBothArrive() {
        StructuredTemplate auto = parser.parse("""
                key: auto-inasistencia
                structure:
                  firma: { nombre: "{inspectorNombre}", rol: "{inspectorRol}" }
                """);
        assertThat(auto.signatures()).hasSize(1);
        assertThat(auto.signatures().get(0).name()).isEqualTo("{inspectorNombre}");

        StructuredTemplate fallo = parser.parse("""
                key: fallo-querella
                structure:
                  firma:
                    - { nombre: "{querellante}", rol: "Querellante", tipo: "notificado", condicion: "querellante != ''" }
                    - { nombre: "{inspectorNombre}", rol: "{inspectorRol}" }
                """);
        assertThat(fallo.signatures()).hasSize(2);
        assertThat(fallo.signatures().get(0).kind()).isEqualTo("notificado");
        assertThat(fallo.signatures().get(0).condition()).isEqualTo("querellante != ''");
        assertThat(fallo.signatures().get(1).kind()).isEmpty();
    }

    /**
     * Las actas no dicen RESUELVE sino DISPONE, y es la misma parte resolutiva. El rotulo
     * es contenido: quien renderiza tiene que saber cual de las dos palabras imprime.
     */
    @Test
    void theActaDisponeIsTheOperativePartAndKeepsItsHeading() {
        StructuredTemplate acta = parser.parse("""
                key: acta-firmeza
                structure:
                  dispone:
                    - "PRIMERO: DECLARAR la firmeza de la orden de comparendo."
                    - "SEGUNDO: REMITIR para cobro coactivo."
                """);

        assertThat(acta.commonOperativeClauses()).hasSize(2);
        assertThat(acta.operativeHeading()).isEqualTo("DISPONE");
    }

    @Test
    void aFalloKeepsResuelveAsItsHeading() {
        StructuredTemplate fallo = parser.parse("""
                key: fallo-querella
                structure:
                  resuelve:
                    comun:
                      - "NOTIFICAR EN ESTRADOS."
                """);

        assertThat(fallo.operativeHeading()).isEqualTo("RESUELVE");
    }

    /** Sin parte resolutiva no se inventa rotulo: una constancia no resuelve nada. */
    @Test
    void aTemplateWithoutAnOperativePartHasNoHeading() {
        assertThat(parser.parse("key: constancia\nstructure: {}\n").operativeHeading()).isEmpty();
    }

    @Test
    void theClosingArrives() {
        assertThat(parser.parse("""
                key: auto-inasistencia
                structure:
                  cierre: "{municipio}, {fechaResolucion en letras}."
                """).closing()).isEqualTo("{municipio}, {fechaResolucion en letras}.");
    }

    /** El bundle real: la tabla y la firma del fallo de querella llegan de verdad. */
    @Test
    void theRealFalloQuerellaArrivesWithItsTableAndItsSignatures() throws IOException {
        StructuredTemplate plantilla = parseBundle("fallo-querella.yaml");

        assertThat(plantilla.dataTable()).isNotEmpty();
        assertThat(plantilla.dataTable()).anySatisfy(row ->
                assertThat(row.label()).isEqualTo("QUERELLANTE"));
        assertThat(plantilla.signatures()).hasSizeGreaterThanOrEqualTo(3);
        // `fallo-querella.yaml` no declara `cierre`; el que lo declara es el acta, abajo.
        assertThat(plantilla.closing()).isEmpty();
    }

    /** Y la parte resolutiva de un acta, que vive bajo `dispone`. */
    @Test
    void theRealActaFirmezaArrivesWithItsDispone() throws IOException {
        StructuredTemplate acta = parseBundle("acta-firmeza.yaml");

        assertThat(acta.commonOperativeClauses()).isNotEmpty();
        assertThat(acta.operativeHeading()).isEqualTo("DISPONE");
        assertThat(acta.signatures()).isNotEmpty();
        assertThat(acta.closing()).isNotEmpty();
    }

    /**
     * El fallo de comparendo --el documento central del sistema-- no declara `firma` sino
     * `constancia_firmas`: cuatro lineas donde firman el solicitado notificado, el testigo y
     * el inspector, con el COMUNIQUESE Y CUMPLASE en medio. No son firmantes con nombre y
     * rol, asi que no caben en `signatures`: llegan como estan.
     */
    @Test
    void theRealFalloComparendoArrivesWithItsSignatureStatements() throws IOException {
        StructuredTemplate fallo = parseBundle("fallo-comparendo.yaml");

        assertThat(fallo.signatureStatements()).hasSize(4);
        assertThat(fallo.signatureStatements()).anySatisfy(line ->
                assertThat(line).contains("COMUNÍQUESE Y CÚMPLASE"));
    }

    /**
     * Las claves que el parser NO lleva, cada una con su motivo. Estar aqui no las arregla:
     * las hace visibles, para que el rojo del trinquete sea una clave nueva y no la deuda
     * que ya conocemos.
     */
    private static final Map<String, String> NO_SE_LLEVAN = Map.ofEntries(
            Map.entry("brain", "metadato del nodo, lo usa la sincronizacion"),
            Map.entry("concept_id", "metadato del nodo"),
            Map.entry("version", "metadato del nodo"),
            Map.entry("liquidador", "calculo de la multa, no texto del documento"),
            Map.entry("pendienteValidacion", "marca de revision del abogado"),
            Map.entry("nota", "nota para quien edita la plantilla; nunca se imprime"),
            Map.entry("nota_variante", "nota para quien edita la plantilla"),
            Map.entry("justificacion", "la norma que sostiene el aparte: es la cita que el "
                    + "documento debe poder mostrar, no una nota; pendiente de llevar"),
            Map.entry("restriccion", "limite para quien redacta, no texto"),
            Map.entry("aplica_solo_si", "condicion en prosa: la decide la variante, no el parser"),
            Map.entry("historia_procesal", "guia en prosa que remite a variantes"),
            Map.entry("pruebas_decretadas", "guia en prosa"),
            Map.entry("decreto_7_1", "numeral del decreto al que corresponde el aparte"),
            Map.entry("parrafos_fijos", "CUENTA de parrafos, no los parrafos: el texto sigue en el TS"),
            Map.entry("parrafos_fijos_pendientes", "cuenta de parrafos aun sin redactar"),
            Map.entry("formato_item", "formato de item de la declaracion; pendiente de llevar"),
            Map.entry("piezas", "las piezas del expediente previo; pendiente de llevar"),
            Map.entry("variantes", "no es un selector: en el fallo de comparendo guarda una parte "
                    + "resolutiva alterna completa --terminacion por inactividad, con sus ordenes y "
                    + "sus citas--; pendiente de llevar"),
            Map.entry("variantes_rnmc", "variantes por causal RNMC; pendiente de llevar"),
            Map.entry("orden", "en prosa, en que orden se numeran las ordenes"),
            // Lo que cada slot declara de si mismo. Llevarlo cambia `slots()` de
            // List<String> a lista de registros, que es contrato que leen `legal` y el
            // frontend: su propio ciclo.
            Map.entry("descripcion", "que es el slot; pendiente de llevar"),
            Map.entry("ejemplo", "ejemplo de valor del slot; pendiente de llevar"),
            Map.entry("formato", "formato esperado del slot; pendiente de llevar"),
            Map.entry("fallback", "que poner si el expediente no lo trae; pendiente de llevar"),
            Map.entry("repetible", "si el slot admite varios valores; pendiente de llevar"),
            Map.entry("valores", "valores admitidos del slot; pendiente de llevar"));

    private static final Set<String> SE_LLEVAN = Set.of(
            "key", "document_type", "slots", "structure",
            "encabezado", "secciones", "resuelve", "dispone", "tabla_datos", "firma", "cierre",
            "constancia_firmas",
            "entidad", "titulo", "epigrafe", "epigrafe_por_sentido",
            "id", "contenido", "redaccion", "formulaico",
            "comun", "por_sentido", "texto",
            "etiqueta", "slot", "valor", "condicion", "nombre", "rol", "tipo");

    /**
     * El trinquete. Si el bundle estrena una clave que nadie lee y nadie declaro, esto se
     * pone rojo nombrandola: arreglalo o declarala, no lo silencies.
     */
    @Test
    void noKeyInTheBundleIsDroppedWithoutBeingNamed() throws IOException {
        assertThat(PLANTILLAS)
                .withFailMessage("las plantillas del bundle no estan donde este test las busca (%s): "
                        + "arreglalo, no lo silencies", PLANTILLAS.toAbsolutePath())
                .isDirectory();

        Set<String> sinNombre = new TreeSet<>();
        try (Stream<Path> files = Files.list(PLANTILLAS)) {
            for (Path yaml : files.filter(f -> f.getFileName().toString().endsWith(".yaml")).toList()) {
                collectKeys(new Yaml().load(Files.readString(yaml)), sinNombre);
            }
        }
        sinNombre.removeAll(SE_LLEVAN);
        sinNombre.removeAll(NO_SE_LLEVAN.keySet());

        assertThat(sinNombre)
                .withFailMessage("el bundle declara claves que el parser ni lee ni declara como "
                        + "no-llevadas: %s. Llevalas o nombralas en NO_SE_LLEVAN con su motivo.", sinNombre)
                .isEmpty();
    }

    /**
     * Solo los niveles por los que el parser navega. No entra en los bloques que no lleva:
     * lo de dentro es asunto de ese bloque, no una clave que alguien olvido leer.
     */
    private static void collectKeys(Object root, Set<String> into) {
        Map<String, Object> plantilla = asMap(root);
        into.addAll(plantilla.keySet());

        Map<String, Object> structure = asMap(plantilla.get("structure"));
        into.addAll(structure.keySet());
        into.addAll(asMap(structure.get("encabezado")).keySet());
        into.addAll(asMap(structure.get("resuelve")).keySet());

        Stream.of("secciones", "tabla_datos", "firma", "slots")
                .flatMap(block -> asList(structure.containsKey(block)
                        ? structure.get(block) : plantilla.get(block)).stream())
                .forEach(row -> into.addAll(asMap(row).keySet()));

        asList(asMap(structure.get("resuelve")).get("comun"))
                .forEach(order -> into.addAll(asMap(order).keySet()));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : Map.of();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asList(Object value) {
        return value instanceof List ? (List<Object>) value : List.of();
    }

    private StructuredTemplate parseBundle(String fileName) throws IOException {
        Path yaml = PLANTILLAS.resolve(fileName);
        assertThat(yaml)
                .withFailMessage("%s no esta en el bundle: arreglalo, no lo silencies", yaml.toAbsolutePath())
                .isRegularFile();
        return parser.parse(Files.readString(yaml));
    }
}
