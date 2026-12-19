package com.tys.legalbases.knowledge.okf;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tys.legalbases.knowledge.KnowledgeNodeEntity;
import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.pgvector.PgVectorFilterExpressionConverter;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * La reingesta solo hacía upsert, así que el documento de un nodo que la tabla ya no
 * tiene se quedaba en {@code okf_concepts_embeddings} y seguía recuperándose:
 * {@code OkfContextResolver.acrossBrains} busca sin filtro. Las cuatro fichas de
 * jurisprudencia que salieron del bundle iban a seguir llegándole al inspector.
 *
 * <p>Se poda por metadato porque el id del fragmento es un hash
 * ({@link com.tys.legalbases.util.VectorDocumentId} sobre {@code idDelNodo + ":" + i}):
 * los fragmentos de un nodo que ya no viene no se pueden enumerar.
 *
 * <p>Todos los datos son ficticios.
 */
class OkfEmbeddingPruneTest {

    private static final String BRAIN = "derecho-policia-convivencia";
    private static final String LIVE = "medida-correctiva-multa";
    private static final String DEPARTED = "inspeccion-convivencia-precedente-t-206-2024";

    private final KnowledgeNodeQueryService knowledgeNodes = mock(KnowledgeNodeQueryService.class);
    private final VectorStore vectorStore = mock(VectorStore.class);
    private final OkfEmbeddingService service =
            new OkfEmbeddingService(knowledgeNodes, vectorStore, new ObjectMapper());

    /** El nodo que ya no viene se va, con todos sus fragmentos: los cubre su `conceptId`. */
    @Test
    void aConceptTheTableNoLongerHoldsIsPruned() {
        when(knowledgeNodes.findByBrain(BRAIN)).thenReturn(List.of(node(LIVE)));

        service.ingestOkfConcepts(BRAIN);

        assertThat(pruneReaches(BRAIN, DEPARTED))
                .describedAs("la poda tiene que alcanzar al nodo que salio del corpus")
                .isTrue();
    }

    /** Y el que sigue estando se queda: su embedding cuesta dinero y tiempo de regenerar. */
    @Test
    void aConceptStillHeldSurvivesThePrune() {
        when(knowledgeNodes.findByBrain(BRAIN)).thenReturn(List.of(node(LIVE)));

        service.ingestOkfConcepts(BRAIN);

        assertThat(pruneReaches(BRAIN, LIVE))
                .describedAs("la poda no puede alcanzar un nodo vigente")
                .isFalse();
    }

    /** Sincronizar un cerebro no habla de los otros diez: cada uno trae su propia lista. */
    @Test
    void anotherBrainIsNeverReachedByThisPrune() {
        when(knowledgeNodes.findByBrain(BRAIN)).thenReturn(List.of(node(LIVE)));

        service.ingestOkfConcepts(BRAIN);

        assertThat(pruneReaches("derecho-civil", "cualquier-nodo"))
                .describedAs("la poda de un cerebro no puede alcanzar a otro")
                .isFalse();
    }

    /** Una lista vacia no es «este cerebro no tiene corpus»: es que no lo sabemos. */
    @Test
    void anEmptyAnswerPrunesNothing() {
        when(knowledgeNodes.findByBrain(BRAIN)).thenReturn(List.of());

        assertThat(service.ingestOkfConcepts(BRAIN)).isZero();

        verify(vectorStore, never()).delete(any(Filter.Expression.class));
        verify(vectorStore, never()).delete(anyString());
        verify(vectorStore, never()).delete(any(List.class));
    }

    /** Y una lectura que falla tampoco: no se sabe nada, no se borra nada. */
    @Test
    void aFailedReadPrunesNothing() {
        when(knowledgeNodes.findByBrain(BRAIN)).thenThrow(new IllegalStateException("la base no responde"));

        assertThatThrownBy(() -> service.ingestOkfConcepts(BRAIN)).isInstanceOf(IllegalStateException.class);

        verify(vectorStore, never()).delete(any(Filter.Expression.class));
        verify(vectorStore, never()).delete(anyString());
        verify(vectorStore, never()).delete(any(List.class));
    }

    /**
     * Si la poda alcanza a un documento. Traduce el filtro con el conversor de produccion —el
     * que decide de verdad— y lee el predicado jsonpath que sale:
     * {@code $."brain" == B && !($."conceptId" == L1) && ...}. Si esa grafia cambiase, ningun
     * documento quedaria alcanzado y {@code aConceptTheTableNoLongerHoldsIsPruned} se
     * pondria rojo: no hay verde silencioso por aqui.
     */
    private boolean pruneReaches(String brain, String conceptId) {
        ArgumentCaptor<Filter.Expression> captor = ArgumentCaptor.forClass(Filter.Expression.class);
        verify(vectorStore).delete(captor.capture());
        String jsonPath = new PgVectorFilterExpressionConverter().convertExpression(captor.getValue());

        // Un filtro que no acota el cerebro alcanza a todos, no a ninguno: si no se lee asi,
        // una poda que se escape de su cerebro deja verde al test que promete lo contrario.
        boolean brainReached = !jsonPath.contains("$.\"brain\"")
                || jsonPath.contains("$.\"brain\" == \"" + brain + "\"");

        return brainReached && !jsonPath.contains("$.\"conceptId\" == \"" + conceptId + "\"");
    }

    private static KnowledgeNodeEntity node(String conceptId) {
        KnowledgeNodeEntity concept = new KnowledgeNodeEntity();
        concept.setConceptId(conceptId);
        concept.setTitle("Nodo de prueba");
        concept.setConceptType("comportamiento");
        concept.setBrainId(BRAIN);
        concept.setWorkspaceType("inspeccion-de-prueba");
        concept.setDocumentBody("Texto breve.");
        concept.setMetadataConfig("{}");
        return concept;
    }
}
