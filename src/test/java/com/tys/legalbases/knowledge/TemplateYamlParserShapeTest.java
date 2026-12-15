package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Las formas que el bundle real declara, y que este parser tiene que leer.
 *
 * <p>Las plantillas las escribe un abogado a mano, asi que {@code resuelve} aparece en dos
 * formas: mapa con {@code comun}/{@code por_sentido} en los fallos, y lista suelta de
 * ordenes en los autos. Hasta el 9 dic 2026 la segunda tumbaba el parseo entero —cast
 * fallido, excepcion tragada, plantilla vacia con 200— y tres de las catorce plantillas
 * salian en blanco por el BFF.
 */
class TemplateYamlParserShapeTest {

    /** El bundle real, al lado del repositorio: el fichero que el runtime monta. */
    private static final Path PLANTILLAS =
            Path.of("..", "okf-bundles", "professional-role", "inspector-policia", "plantillas");

    private final TemplateYamlParser parser = new TemplateYamlParser();

    private static final String AUTO_CON_RESUELVE_EN_LISTA = """
            key: auto-inasistencia
            document_type: auto
            slots:
              - key: solicitado
            structure:
              encabezado:
                entidad: INSPECCION DE POLICIA
                titulo: AUTO
              secciones:
                - id: antecedentes
                  titulo: Antecedentes
                  contenido: "No comparecio {solicitado}."
              resuelve:
                - "PRIMERO: SUSPENDER el proceso por tres dias."
                - "SEGUNDO: ADVERTIR que vencido el termino se resuelve de fondo."
            """;

    /**
     * Lo que de verdad dolia: una forma inesperada en un campo se llevaba el documento
     * entero, no solo ese campo.
     */
    @Test
    void aResuelveDeclaredAsAListKeepsTheRestOfTheTemplate() {
        StructuredTemplate plantilla = parser.parse(AUTO_CON_RESUELVE_EN_LISTA);

        assertThat(plantilla.key()).isEqualTo("auto-inasistencia");
        assertThat(plantilla.header().title()).isEqualTo("AUTO");
        assertThat(plantilla.slots()).containsExactly("solicitado");
        assertThat(plantilla.sections()).hasSize(1);
    }

    /** Y las ordenes son contenido, no ruido: entran como las comunes. */
    @Test
    void aResuelveDeclaredAsAListArrivesAsTheCommonOperativeClauses() {
        assertThat(parser.parse(AUTO_CON_RESUELVE_EN_LISTA).commonOperativeClauses())
                .containsExactly(
                        "PRIMERO: SUSPENDER el proceso por tres dias.",
                        "SEGUNDO: ADVERTIR que vencido el termino se resuelve de fondo.");
    }

    /**
     * {@code fallo-querella.yaml} declara un epigrafe por sentido, igual que declara las
     * ordenes por sentido. Sin esto el fallo que resuelve una querella sale sin la linea
     * que dice de que se trata.
     */
    @Test
    void theEpigraphPerSentidoArrivesForEachSentido() {
        StructuredTemplate plantilla = parser.parse("""
                key: fallo-querella
                structure:
                  encabezado:
                    titulo: FALLO
                    epigrafe_por_sentido:
                      absuelve: "POR MEDIO DEL CUAL SE ABSUELVE"
                      sanciona: "POR MEDIO DEL CUAL SE IMPONE MEDIDA CORRECTIVA"
                """);

        assertThat(plantilla.header().epigraphBySentido())
                .containsEntry("absuelve", "POR MEDIO DEL CUAL SE ABSUELVE")
                .containsEntry("sanciona", "POR MEDIO DEL CUAL SE IMPONE MEDIDA CORRECTIVA");
    }

    /** Un epigrafe suelto sigue llegando donde siempre; las dos formas conviven. */
    @Test
    void aSingleEpigraphStillArrivesWhereItAlwaysDid() {
        StructuredTemplate plantilla = parser.parse("""
                key: acta-firmeza
                structure:
                  encabezado:
                    epigrafe: "POR MEDIO DE LA CUAL SE DECLARA LA FIRMEZA"
                """);

        assertThat(plantilla.header().epigraph()).isEqualTo("POR MEDIO DE LA CUAL SE DECLARA LA FIRMEZA");
        assertThat(plantilla.header().epigraphBySentido()).isEmpty();
    }

    /**
     * El trinquete que faltaba: ninguna plantilla del bundle puede salir en blanco. Si se
     * pone rojo, nombra el fichero — una plantilla vacia con 200 es el fallo que nadie ve.
     */
    @Test
    void noTemplateInTheBundleParsesIntoAnEmptyOne() throws IOException {
        assertThat(PLANTILLAS)
                .withFailMessage("las plantillas del bundle no estan donde este test las busca (%s): "
                        + "arreglalo, no lo silencies", PLANTILLAS.toAbsolutePath())
                .isDirectory();

        List<String> vacias;
        try (Stream<Path> files = Files.list(PLANTILLAS)) {
            vacias = files.filter(f -> f.getFileName().toString().endsWith(".yaml"))
                    .filter(this::parsesIntoAnEmptyTemplate)
                    .map(f -> f.getFileName().toString())
                    .toList();
        }

        assertThat(vacias)
                .withFailMessage("estas plantillas del bundle salen vacias del parser: %s", vacias)
                .isEmpty();
    }

    private boolean parsesIntoAnEmptyTemplate(Path yaml) {
        try {
            StructuredTemplate plantilla = parser.parse(Files.readString(yaml));
            return plantilla.key().isEmpty() && plantilla.sections().isEmpty();
        } catch (IOException e) {
            throw new IllegalStateException("no se pudo leer " + yaml, e);
        }
    }
}
