package com.tys.legalbases.knowledge.okf;

import com.tys.legalbases.knowledge.KnowledgeNodeEntity;
import com.tys.legalbases.knowledge.KnowledgeNodeQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * El cuerpo del nodo rector, para que viaje con el contexto OKF que este servicio sirve.
 *
 * <p><b>Esta NO es la compuerta que decide si se llama al modelo.</b> Esa manda en
 * {@code legal}, que es donde se hace la llamada (decision de la Tarea 4, 27 nov 2026):
 * preguntarla por HTTP metia un salto de red entre el permiso y el uso. Lo que es de aqui
 * es filtrar {@code ia_enabled} en lo que devuelve la busqueda semantica, y eso es la
 * Tarea 9: hasta entonces {@link #requireIaEnabled} se queda <b>sin llamador</b>, puesto
 * para ella y no para nadie mas.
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
