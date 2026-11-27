package com.tys.legalbases.knowledge.okf;

import org.springframework.util.StringUtils;

import java.util.Optional;

/**
 * Lo que hay que saber para recuperar contexto OKF: el texto con el que se busca, el
 * cerebro del despacho que llama, el nodo que gobierna el trámite si lo hay, y si la
 * consulta es la de un expediente o la del chat general.
 *
 * <p>El cerebro llega en la petición y no se resuelve aquí: quien conoce la oficina que
 * llama es el servicio que atiende la sesión.
 */
public record OkfSearchRequest(String query, String brain, String activeConceptId, OkfSearchScope scope) {

    /** El texto con el que se busca cuando lo hay. Ausente o en blanco es lo mismo: no se busca. */
    public Optional<String> queryText() {
        return Optional.ofNullable(query).filter(StringUtils::hasText);
    }

    public Optional<String> brainRef() {
        return Optional.ofNullable(brain).filter(StringUtils::hasText);
    }

    /** Governing concept id when present and non-blank; empty means no extra context. */
    public Optional<String> activeConcept() {
        return Optional.ofNullable(activeConceptId).filter(StringUtils::hasText);
    }

    /** Sin alcance declarado se asume el del expediente, que es el camino acotado. */
    public OkfSearchScope scopeOrCase() {
        return Optional.ofNullable(scope).orElse(OkfSearchScope.CASE);
    }
}
