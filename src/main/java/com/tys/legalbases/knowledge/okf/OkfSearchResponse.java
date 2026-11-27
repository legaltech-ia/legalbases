package com.tys.legalbases.knowledge.okf;

import org.springframework.ai.document.Document;

import java.util.List;

/**
 * Lo recuperado del OKF, y nada más. <b>Aquí no hay veredicto</b>: qué significa que el
 * OKF no tenga nada sobre algo es cosa de quien habla con el modelo, no de quien guarda
 * el conocimiento.
 */
public record OkfSearchResponse(List<OkfConceptDTO> concepts) {

    public static OkfSearchResponse of(List<Document> documents) {
        return new OkfSearchResponse(OkfConceptDTO.of(documents));
    }
}
