package com.tys.legalbases.knowledge.okf;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Fija lo que legal va a pedir por HTTP: qué recupera cada alcance y qué sale por el
 * endpoint. El almacén vectorial contesta según el filtro que se le pida, que es la
 * única forma de ver si la búsqueda se queda dentro del cerebro o barre el corpus.
 */
class OkfSearchTest {

    private static final String BRAIN = "derecho-policia-convivencia";

    private final List<String> askedFilters = new ArrayList<>();
    private final VectorStore vectorStore = mock(VectorStore.class);
    private final KnowledgeNodeGate gate = mock(KnowledgeNodeGate.class);
    private final OkfContextResolver resolver = new OkfContextResolver(vectorStore, gate);

    @Test
    void generalChatBringsThePlatformNodeAndTheWholeCorpusWithoutRepeatingIt() {
        Document platform = node("plataforma", "Legaltech apoya al inspector");
        Document procedure = node("procedimiento", "El comparendo impugnado se tramita de oficio");
        answerWith(filter -> Optional.ofNullable(filter)
                .map(expression -> expression.contains("plataforma-legaltech") ? platform : procedure)
                .orElse(procedure));

        List<Document> found = resolver.search(
                new OkfSearchRequest("qué hago con un comparendo", BRAIN, null, OkfSearchScope.GENERAL_CHAT));

        assertThat(found).containsExactly(platform, procedure);
        assertThat(askedFilters).as("el chat general barre el corpus entero").contains((String) null);
    }

    @Test
    void theCaseScopeNeverLeavesItsBrain() {
        answerWith(filter -> node("rol", "Inspector de Policía"));

        resolver.search(new OkfSearchRequest("los hechos del expediente", BRAIN, null, OkfSearchScope.CASE));

        assertThat(askedFilters)
                .isNotEmpty()
                .as("ningún filtro del camino del expediente puede salirse del cerebro")
                .allSatisfy(filter -> assertThat(filter).contains("brain").contains(BRAIN));
    }

    @Test
    void theGoverningNodeTravelsWithTheCaseContext() {
        Document procedure = node("procedimiento", "El comparendo impugnado se tramita de oficio");
        Document governing = Document.builder().text("Esta etapa la gobierna el art. 2.2.8.18.3.3").build();
        answerWith(filter -> procedure);
        when(gate.nodeContext("queja-sin-conciliacion")).thenReturn(List.of(governing));

        List<Document> found = resolver.search(
                new OkfSearchRequest("los hechos", BRAIN, "queja-sin-conciliacion", OkfSearchScope.CASE));

        assertThat(found).containsExactly(procedure, governing);
    }

    /**
     * Sin texto no se busca, y eso incluye la cadena vacía: una consulta vacía pasaba el filtro,
     * pagaba la invocación a Bedrock y con el umbral de identidad en 0.0 devolvía contexto
     * arbitrario, que es lo que acabaría en el prompt del inspector.
     */
    @Test
    void aQuerylessSearchNeverReachesTheStore() {
        answerWith(filter -> node("rol", "Inspector de Policía"));

        List.of(new OkfSearchRequest(null, BRAIN, null, OkfSearchScope.GENERAL_CHAT),
                        new OkfSearchRequest("", BRAIN, null, OkfSearchScope.GENERAL_CHAT),
                        new OkfSearchRequest("   ", BRAIN, null, OkfSearchScope.CASE))
                .forEach(request -> assertThat(resolver.search(request))
                        .as("consulta sin texto: %s", request)
                        .isEmpty());

        assertThat(askedFilters).as("al almacén vectorial no se le pregunta nada").isEmpty();
    }

    @Test
    void theSearchEndpointAnswersWithTheConceptsAndTheirMetadata() throws Exception {
        OkfContextResolver stub = mock(OkfContextResolver.class);
        when(stub.search(any())).thenReturn(List.of(node("procedimiento", "Se tramita de oficio")));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new OkfSearchController(stub)).build();

        mockMvc.perform(MockMvcRequestBuilders.post("/api/knowledge/okf/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"qué hago\",\"brain\":\"" + BRAIN + "\",\"scope\":\"GENERAL_CHAT\"}"))
                .andExpect(MockMvcResultMatchers.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.concepts[0].text").value("Se tramita de oficio"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.concepts[0].metadata.type").value("procedimiento"))
                .andExpect(MockMvcResultMatchers.jsonPath("$.concepts[0].metadata.brain").value(BRAIN));
    }

    /** Lo que el revisor midió: sin `query`, Spring AI estallaba y el endpoint devolvía 500. */
    @Test
    void theSearchEndpointDoesNotBlowUpWithoutAQuery() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new OkfSearchController(resolver)).build();

        mockMvc.perform(MockMvcRequestBuilders.post("/api/knowledge/okf/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brain\":\"" + BRAIN + "\",\"scope\":\"GENERAL_CHAT\"}"))
                .andExpect(MockMvcResultMatchers.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.concepts").isEmpty());
    }

    /** El almacén contesta según el filtro pedido, y de paso lo apunta. */
    private void answerWith(Function<String, Document> byFilter) {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenAnswer(call -> {
            String filter = call.<SearchRequest>getArgument(0).getFilterExpression() == null
                    ? null
                    : call.<SearchRequest>getArgument(0).getFilterExpression().toString();
            askedFilters.add(filter);
            return List.of(byFilter.apply(filter));
        });
    }

    private static Document node(String type, String text) {
        return Document.builder()
                .id(type + "-node")
                .text(text)
                .metadata(Map.of("brain", BRAIN, "type", type))
                .build();
    }
}
