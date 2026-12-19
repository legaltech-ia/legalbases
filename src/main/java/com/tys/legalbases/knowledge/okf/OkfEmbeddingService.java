package com.tys.legalbases.knowledge.okf;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tys.legalbases.knowledge.KnowledgeNodeEntity;
import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import com.tys.legalbases.util.Advisory;
import com.tys.legalbases.util.VectorDocumentId;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class OkfEmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(OkfEmbeddingService.class);
    private static final TypeReference<Map<String, Object>> METADATA_CONFIG_TYPE = new TypeReference<>() {
    };
    private static final TokenTextSplitter SPLITTER = new TokenTextSplitter();

    private final KnowledgeNodeQueryService knowledgeNodes;

    @Qualifier("vectorOkfConcepts")
    private final VectorStore vectorStore;

    private final ObjectMapper objectMapper;

    /**
     * Ingests all OKF concepts of a brain into the vector store, read from this
     * service's own knowledge_nodes table. Bundle files (okf-bundles/) are only
     * the first-load/publication source; the database is the runtime source of
     * truth once KnowledgeGraphSyncService has synced them.
     * Each concept becomes a Document with filterable metadata
     * (brain, workspace, type, conceptId, title).
     */
    public int ingestOkfConcepts(String brainId) {
        log.info("Starting OKF ingestion for brain: {}", brainId);

        List<KnowledgeNodeEntity> concepts = knowledgeNodes.findByBrain(brainId);
        if (concepts.isEmpty()) {
            log.warn("No concepts found for brain '{}': nothing ingested and nothing pruned", brainId);
            return 0;
        }

        List<Document> documents = concepts.stream()
                .map(this::toDocument)
                .flatMap(doc -> chunked(doc).stream())
                .collect(Collectors.toList());

        vectorStore.accept(documents);
        pruneDepartedConcepts(brainId, concepts);

        log.info("Ingested {} chunks from {} OKF concepts for brain '{}'", documents.size(), concepts.size(), brainId);
        return documents.size();
    }

    /**
     * Un nodo que la tabla ya no tiene conservaba sus documentos y seguía recuperándose:
     * {@code OkfContextResolver.acrossBrains} busca sin filtro ninguno. Pasó con las cuatro
     * fichas de jurisprudencia que salieron del bundle.
     *
     * <p>Se poda por metadato y no por id: el id del fragmento es
     * {@code VectorDocumentId.of(idDelNodo + ":" + i)}, un hash, así que los fragmentos de un
     * nodo que ya no viene no se pueden enumerar; su {@code conceptId}, que todos llevan, los
     * cubre todos.
     *
     * <p>Se poda después del upsert y solo con la lista en mano. Una lista vacía no es «este
     * cerebro no tiene corpus», es que no lo sabemos: no se borra nada. Y una lectura que
     * falla nunca llega hasta aquí.
     */
    private void pruneDepartedConcepts(String brainId, List<KnowledgeNodeEntity> concepts) {
        List<String> liveConceptIds = concepts.stream()
                .map(KnowledgeNodeEntity::getConceptId)
                .distinct()
                .toList();

        FilterExpressionBuilder filter = new FilterExpressionBuilder();
        Optional.of(liveConceptIds)
                .filter(ids -> !ids.isEmpty())
                .map(ids -> filter.and(filter.eq("brain", brainId), filter.nin("conceptId", ids.toArray())).build())
                .ifPresent(departed -> {
                    vectorStore.delete(departed);
                    log.info("Pruned OKF documents of brain '{}' outside its {} current concepts",
                            brainId, liveConceptIds.size());
                });
    }

    /**
     * Builds a stable document id from brain + workspace + conceptId.
     * PgVectorStore upserts on the document id (DELETE + INSERT in a transaction):
     * reusing the same id on every sync run overwrites the existing embedding.
     */
    private String stableDocumentId(KnowledgeNodeEntity concept) {
        String workspacePart = concept.getWorkspaceType() != null ? concept.getWorkspaceType() : "global";
        return VectorDocumentId.of(concept.getBrainId() + ":" + workspacePart + ":" + concept.getConceptId());
    }

    private Document toDocument(KnowledgeNodeEntity concept) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("brain", concept.getBrainId());
        metadata.put("workspace", concept.getWorkspaceType() != null ? concept.getWorkspaceType() : "");
        metadata.put("type", concept.getConceptType());
        metadata.put("conceptId", concept.getConceptId());
        metadata.put("title", concept.getTitle());

        // metadataConfig carries the concept's raw frontmatter (core,
        // rolProfesional, ...) as the bundle sync persisted it; existing keys above win.
        metadataConfigOf(concept).forEach((key, value) -> metadata.merge(key, String.valueOf(value), (existing, ignored) -> existing));

        String body = concept.getDocumentBody() != null ? concept.getDocumentBody() : "";
        String text = concept.getTitle() + "\n\n" + body;

        return Document.builder()
                .id(stableDocumentId(concept))
                .text(text)
                .metadata(metadata)
                .build();
    }

    /**
     * A whole node can exceed the embedding model's input limit (the police brain's
     * 17k-char state machine did, and it failed the entire brain's ingestion), so
     * every node is split before embedding. Chunk ids keep the node's stable id plus
     * un indice, y pasan otra vez por VectorDocumentId: pegarle ":0" a un UUID ya
     * convertido no es un UUID, y pgvector rechazaba la ingesta de los once cerebros
     * con "UUID string too large" como aviso no fatal, dejando el almacen en cero.
     */
    private List<Document> chunked(Document document) {
        List<Document> parts = SPLITTER.apply(List.of(document));
        // ponytail: un nodo que se va lo cubre pruneDepartedConcepts por su conceptId; uno que
        // solo encoge deja su ultimo fragmento, porque su conceptId sigue vigente. Haria falta
        // llevar el indice del fragmento en el metadato.
        return IntStream.range(0, parts.size())
                .mapToObj(i -> Document.builder()
                        .id(VectorDocumentId.of(document.getId() + ":" + i))
                        .text(parts.get(i).getText())
                        .metadata(document.getMetadata())
                        .build())
                .collect(Collectors.toList());
    }

    private Map<String, Object> metadataConfigOf(KnowledgeNodeEntity concept) {
        return Advisory.getChecked("parse metadataConfig for " + concept.getConceptId(),
                        () -> objectMapper.readValue(concept.getMetadataConfig(), METADATA_CONFIG_TYPE))
                .orElseGet(Map::of);
    }
}
