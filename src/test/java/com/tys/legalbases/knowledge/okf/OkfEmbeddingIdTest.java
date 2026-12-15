package com.tys.legalbases.knowledge.okf;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tys.legalbases.knowledge.KnowledgeNodeEntity;
import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * La columna {@code id} de pgvector es de tipo uuid. El troceo de nodos largos
 * construía el id del fragmento pegándole {@code ":" + i} al id del nodo, que
 * <b>ya</b> venía convertido a UUID: el resultado no era un UUID y Postgres
 * rechazaba la escritura con "UUID string too large".
 *
 * <p>El fallo no se veía: la sincronización de cerebros lo registra como aviso
 * no fatal, así que el servicio arrancaba sano con los once cerebros en cero
 * documentos y el chat respondía de memoria del modelo, sin corpus jurídico.
 *
 * <p>Todos los datos son ficticios.
 */
class OkfEmbeddingIdTest {

    private final KnowledgeNodeQueryService knowledgeNodes = mock(KnowledgeNodeQueryService.class);
    private final VectorStore vectorStore = mock(VectorStore.class);
    private final OkfEmbeddingService service =
            new OkfEmbeddingService(knowledgeNodes, vectorStore, new ObjectMapper());

    private static KnowledgeNodeEntity node(String body) {
        KnowledgeNodeEntity concept = new KnowledgeNodeEntity();
        concept.setConceptId("medida-correctiva-multa");
        concept.setTitle("Multa general");
        concept.setConceptType("comportamiento");
        concept.setBrainId("derecho-policia-convivencia");
        concept.setWorkspaceType("inspeccion-de-prueba");
        concept.setDocumentBody(body);
        concept.setMetadataConfig("{}");
        return concept;
    }

    /** Un nodo corto cabe en un solo fragmento; su id sigue siendo un UUID. */
    @Test
    void theIdOfASingleChunkIsAUuid() {
        when(knowledgeNodes.findByBrain(anyString())).thenReturn(List.of(node("Texto breve.")));

        service.ingestOkfConcepts("derecho-policia-convivencia");

        everyWrittenIdIsAUuid();
    }

    /**
     * Un nodo largo se parte en varios fragmentos, que es donde estaba el fallo:
     * el id de cada uno tiene que seguir siendo un UUID, y distinto del de sus
     * hermanos para que el upsert no los pise entre sí.
     */
    @Test
    void theIdOfEveryChunkOfALongNodeIsADistinctUuid() {
        when(knowledgeNodes.findByBrain(anyString())).thenReturn(List.of(node("Parrafo del nodo. ".repeat(4000))));

        service.ingestOkfConcepts("derecho-policia-convivencia");

        List<String> ids = everyWrittenIdIsAUuid();
        assertThat(ids).hasSizeGreaterThan(1).doesNotHaveDuplicates();
    }

    private List<String> everyWrittenIdIsAUuid() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Document>> written = ArgumentCaptor.forClass(List.class);
        verify(vectorStore).accept(written.capture());

        List<String> ids = written.getValue().stream().map(Document::getId).toList();
        assertThat(ids).isNotEmpty();
        ids.forEach(id -> assertThatCode(() -> UUID.fromString(id))
                .withFailMessage("pgvector exige un uuid en la columna id, y llego '%s'", id)
                .doesNotThrowAnyException());
        return ids;
    }
}
