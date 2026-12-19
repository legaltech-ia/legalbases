package com.tys.legalbases.util;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Convierte la clave lógica y legible de un documento en el UUID que exige la
 * columna {@code id} de {@code PgVectorStore}.
 *
 * <p>Con MongoDB Atlas el id del documento podía ser cualquier cadena, así que
 * los servicios de ingesta usaban claves legibles: {@code case_<id>},
 * {@code norm_<id>_art_<id>}, {@code <cerebro>:<workspace>:<conceptId>}. Al
 * migrar a pgvector esas cadenas dejaron de valer y toda inserción fallaba con
 * {@code Invalid UUID string}, dejando los tres almacenes vectoriales en cero
 * filas sin que nada más de la cadena se quejara.
 *
 * <p>La derivación es determinista, y eso es justo lo que hace falta: los tres
 * servicios dependen de que el mismo documento lógico dé siempre el mismo id,
 * porque es así como una sincronización sobreescribe el embedding anterior en
 * vez de duplicarlo. La clave legible se conserva en los metadatos, que es
 * donde se consulta.
 */
public final class VectorDocumentId {

    private VectorDocumentId() {
    }

    /** Mismo texto, mismo UUID, siempre. */
    public static String of(String logicalKey) {
        return UUID.nameUUIDFromBytes(logicalKey.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
