package com.tys.legalbases.knowledge.okf;

import com.tys.legalbases.knowledge.KnowledgeNodeEntity;
import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Single choke point between AI pipelines and the knowledge graph: enforces
 * the ia_enabled flag before any LLM call and supplies the node's body as
 * prompt context when allowed.
 */
@Service
@RequiredArgsConstructor
public class KnowledgeNodeGate {

    private final KnowledgeNodeQueryService knowledgeNodes;

    public void requireIaEnabled(String conceptId) {
        knowledgeNodes.findByConceptId(conceptId)
                .map(KnowledgeNodeEntity::getIaEnabled)
                .filter(Boolean.FALSE::equals)
                .ifPresent(disabled -> {
                    throw new IaDisabledException(conceptId);
                });
    }

    public List<Document> nodeContext(String conceptId) {
        return knowledgeNodes.findByConceptId(conceptId)
                .map(KnowledgeNodeEntity::getDocumentBody)
                .filter(body -> !body.isBlank())
                .map(body -> List.of(Document.builder().text(body).build()))
                .orElse(List.of());
    }
}
