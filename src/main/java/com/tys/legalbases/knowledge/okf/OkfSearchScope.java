package com.tys.legalbases.knowledge.okf;

import org.springframework.ai.document.Document;

import java.util.List;

/**
 * Los dos caminos de recuperación del OKF. Cada uno sabe cuál pedir, así que añadir
 * un tercero no toca al resolutor ni al controlador.
 */
public enum OkfSearchScope {

    /** El del expediente: acotado al cerebro del despacho. */
    CASE {
        @Override
        List<Document> resolvedBy(OkfContextResolver resolver, OkfSearchRequest request) {
            return resolver.resolve(request);
        }
    },

    /** El del chat de la plataforma: el cerebro activo más el corpus entero. */
    GENERAL_CHAT {
        @Override
        List<Document> resolvedBy(OkfContextResolver resolver, OkfSearchRequest request) {
            return resolver.resolveForGeneralChat(request);
        }
    };

    abstract List<Document> resolvedBy(OkfContextResolver resolver, OkfSearchRequest request);
}
