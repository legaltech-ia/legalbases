package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Qué documentos puede personalizar el despacho lo decide el OKF, no el código: un abogado
 * añade una clave al checklist y {@code /api/template-resolution} la resuelve, sin despliegue.
 *
 * <p>Hasta el 9 dic 2026 la lista estaba cableada aquí con las mismas diez claves que el YAML,
 * así que ese cambio solo le movía el rótulo a la pantalla de Ajustes.
 */
@ExtendWith(MockitoExtension.class)
class PersonalizableDocumentsComeFromOkfTest {

    /** El bundle real, al lado del repositorio: el fichero que el runtime monta. */
    private static final Path CHECKLIST_FILE = Path.of("..", "okf-bundles")
            .resolve(PersonalizableDocumentCatalog.CHECKLIST_SOURCE_KEY);

    @Mock
    private KnowledgeNodeRepository repository;

    @Test
    void theDocumentKeysAreReadFromTheChecklistNode() {
        givenChecklistBody("""
                concept_id: inspector-policia-checklist-configuracion-despacho
                items:
                  - key: membrete
                    label: "Membrete"
                    tipo: archivo
                  - key: plantillas-personalizadas
                    label: "Plantillas propias"
                    tipo: plantillas
                    documentos:
                      - acta-firmeza
                      - fallo-comparendo
                """);

        assertThat(catalog().documentKeys()).containsExactly("acta-firmeza", "fallo-comparendo");
    }

    /** Una clave nueva en el YAML llega sola: es lo que compra la mudanza. */
    @Test
    void aKeyAddedToTheYamlIsResolvedWithoutTouchingTheCode() {
        givenChecklistBody("""
                items:
                  - key: plantillas-personalizadas
                    tipo: plantillas
                    documentos:
                      - fallo-querella
                """);
        String sistemaSourceKey = "professional-role/inspector-policia/plantillas/fallo-querella.yaml";
        lenient().when(repository.findBySourceKeyStartingWith(anyString())).thenReturn(List.of());
        when(repository.findBySourceKey(sistemaSourceKey))
                .thenReturn(Optional.of(node("fallo-querella-sistema", sistemaSourceKey)));

        List<TemplateResolution> resolutions =
                new TemplateResolutionService(repository, catalog()).resolveAll(null, null, null);

        assertThat(resolutions).singleElement()
                .satisfies(resolution -> {
                    assertThat(resolution.documentKey()).isEqualTo("fallo-querella");
                    assertThat(resolution.resolvedConceptId()).isEqualTo("fallo-querella-sistema");
                });
    }

    /** Sin nodo no hay lista: vacía y con aviso, nunca una lista de repuesto escrita en Java. */
    @Test
    void withoutTheChecklistNodeThereIsNoFallbackListInTheCode() {
        when(repository.findBySourceKey(PersonalizableDocumentCatalog.CHECKLIST_SOURCE_KEY))
                .thenReturn(Optional.empty());

        assertThat(catalog().documentKeys()).isEmpty();
    }

    /**
     * El trinquete: el fichero del bundle sigue declarando el ítem que este lector busca. Si
     * alguien lo renombra o le quita {@code documentos}, el despacho se queda sin plantillas
     * personalizables y nada más lo dice.
     */
    @Test
    void theBundleStillDeclaresTheItemThisReaderLooksFor() throws Exception {
        assertThat(CHECKLIST_FILE)
                .withFailMessage("el checklist del bundle no esta donde este lector lo busca (%s): "
                        + "arreglalo, no lo silencies", CHECKLIST_FILE.toAbsolutePath())
                .isRegularFile();

        List<String> keys = parseBundle();

        assertThat(keys)
                .withFailMessage("%s ya no declara documentos bajo el item 'plantillas-personalizadas': "
                        + "Ajustes se queda sin plantillas que ofrecer",
                        PersonalizableDocumentCatalog.CHECKLIST_SOURCE_KEY)
                .isNotEmpty()
                .contains("fallo-comparendo", "acta-firmeza");
    }

    private List<String> parseBundle() throws Exception {
        when(repository.findBySourceKey(PersonalizableDocumentCatalog.CHECKLIST_SOURCE_KEY))
                .thenReturn(Optional.of(bodyNode(Files.readString(CHECKLIST_FILE))));
        return catalog().documentKeys();
    }

    private PersonalizableDocumentCatalog catalog() {
        return new PersonalizableDocumentCatalog(repository);
    }

    private void givenChecklistBody(String yaml) {
        when(repository.findBySourceKey(PersonalizableDocumentCatalog.CHECKLIST_SOURCE_KEY))
                .thenReturn(Optional.of(bodyNode(yaml)));
    }

    private KnowledgeNodeEntity bodyNode(String yaml) {
        KnowledgeNodeEntity node = new KnowledgeNodeEntity();
        node.setConceptId("inspector-policia-checklist-configuracion-despacho");
        node.setSourceKey(PersonalizableDocumentCatalog.CHECKLIST_SOURCE_KEY);
        node.setDocumentBody(yaml);
        return node;
    }

    private KnowledgeNodeEntity node(String conceptId, String sourceKey) {
        KnowledgeNodeEntity node = new KnowledgeNodeEntity();
        node.setConceptId(conceptId);
        node.setSourceKey(sourceKey);
        return node;
    }
}
