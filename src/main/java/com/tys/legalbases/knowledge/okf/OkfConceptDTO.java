package com.tys.legalbases.knowledge.okf;

import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Un fragmento de conocimiento OKF tal como viaja por HTTP. No se serializa el
 * {@code Document} de Spring AI: su forma es del almacén vectorial y el llamador solo
 * necesita el texto, de qué nodo salió y los metadatos con los que fue indexado.
 */
public record OkfConceptDTO(String id, String text, Map<String, Object> metadata) {

    public static OkfConceptDTO of(Document document) {
        return new OkfConceptDTO(
                document.getId(),
                Optional.ofNullable(document.getText()).orElse(""),
                Optional.ofNullable(document.getMetadata()).orElseGet(Map::of));
    }

    public static List<OkfConceptDTO> of(List<Document> documents) {
        return documents.stream().map(OkfConceptDTO::of).toList();
    }
}
