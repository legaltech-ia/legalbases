package com.tys.legalbases.knowledge;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * La plantilla con su estructura, que es lo que `legal` lee para saber qué apartes son
 * fórmula del despacho y no pedírselos al modelo.
 *
 * <p>Llega aquí porque es contenido OKF puro: pasa por la cascada
 * inspector→oficina→sistema y lee el cuerpo del nodo, sin `sessionid`, sin `caseId` y sin
 * `CaseAccessResolver`. El `/{conceptId}/render` de legalcase, que sí es dato de caso, se
 * queda allí.
 */
class StructuredTemplateEndpointTest {

    private static final String PLANTILLA = """
            key: fallo-comparendo
            document_type: resolucion
            structure:
              encabezado:
                entidad: INSPECCION DE POLICIA
                titulo: RESOLUCION
              secciones:
                - id: competencia
                  titulo: Competencia
                  contenido: "Es competente el inspector del municipio de {municipio}."
                  formulaico: true
                - id: hechos
                  titulo: Hechos
                  redaccion: "Relata los hechos en orden cronologico."
                  formulaico: false
            """;

    private final TemplateResolutionService cascade = mock(TemplateResolutionService.class);
    private final KnowledgeNodeQueryService nodes = mock(KnowledgeNodeQueryService.class);

    private MockMvc endpoint() {
        return MockMvcBuilders.standaloneSetup(
                new StructuredTemplateController(cascade, nodes, new TemplateYamlParser())).build();
    }

    /**
     * El aparte formulario sale con su texto y su marca. Son los tres campos que
     * `ApartesFormularios` de legal lee: sin `formulaico` el modelo redactaría la
     * competencia, y que la competencia cambiara de una generación a otra era el síntoma
     * de estarla generando.
     */
    @Test
    void thePlantillaArrivesWithItsFormulaicSectionsMarked() throws Exception {
        when(cascade.resolveDocument(any(), any(), any(), any()))
                .thenReturn(Optional.of(resolutionTo("fallo-comparendo")));
        when(nodes.findByConceptId("fallo-comparendo")).thenReturn(Optional.of(nodeWith(PLANTILLA)));

        endpoint().perform(MockMvcRequestBuilders.get("/api/templates/fallo-comparendo/plantilla"))
                .andExpect(MockMvcResultMatchers.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.key").value("fallo-comparendo"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.sections[0].id").value("competencia"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.sections[0].formulaic").value(true))
                .andExpect(MockMvcResultMatchers.jsonPath("$.sections[0].content")
                        .value("Es competente el inspector del municipio de {municipio}."))
                .andExpect(MockMvcResultMatchers.jsonPath("$.sections[1].formulaic").value(false));
    }

    /**
     * La guía NUNCA se imprime: volcarla en `content` metería «relata en orden
     * cronologico…» dentro de un fallo firmado.
     */
    @Test
    void theGuidanceNeverArrivesAsPrintableContent() throws Exception {
        when(cascade.resolveDocument(any(), any(), any(), any()))
                .thenReturn(Optional.of(resolutionTo("fallo-comparendo")));
        when(nodes.findByConceptId("fallo-comparendo")).thenReturn(Optional.of(nodeWith(PLANTILLA)));

        endpoint().perform(MockMvcRequestBuilders.get("/api/templates/fallo-comparendo/plantilla"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.sections[1].content").value(""))
                .andExpect(MockMvcResultMatchers.jsonPath("$.sections[1].guidance")
                        .value("Relata los hechos en orden cronologico."));
    }

    /** La cascada va por `documentKey`, para que el override de un despacho no se ignore. */
    @Test
    void theCascadeResolvesTheKeyAndTheBodyComesFromTheResolvedNode() throws Exception {
        when(cascade.resolveDocument("fallo-comparendo", "inspeccion-primera", "17001-icp", "un-inspector"))
                .thenReturn(Optional.of(resolutionTo("override-de-la-primera")));
        when(nodes.findByConceptId("override-de-la-primera"))
                .thenReturn(Optional.of(nodeWith("key: la-del-despacho\nstructure: {}\n")));

        endpoint().perform(MockMvcRequestBuilders.get("/api/templates/fallo-comparendo/plantilla")
                        .param("workspaceId", "inspeccion-primera")
                        .param("instanceId", "17001-icp")
                        .param("inspectorId", "un-inspector"))
                .andExpect(MockMvcResultMatchers.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.key").value("la-del-despacho"));
    }

    /** Sin plantilla resuelta, 404 y no una plantilla vacia que parezca buena. */
    @Test
    void anUnresolvedKeyAnswers404() throws Exception {
        when(cascade.resolveDocument(any(), any(), any(), any())).thenReturn(Optional.empty());

        endpoint().perform(MockMvcRequestBuilders.get("/api/templates/no-existe/plantilla"))
                .andExpect(MockMvcResultMatchers.status().isNotFound());
    }

    private static TemplateResolution resolutionTo(String conceptId) {
        return new TemplateResolution("fallo-comparendo", conceptId, "rol/.../" + conceptId, "sistema");
    }

    private static KnowledgeNodeEntity nodeWith(String documentBody) {
        KnowledgeNodeEntity node = new KnowledgeNodeEntity();
        node.setDocumentBody(documentBody);
        return node;
    }
}
