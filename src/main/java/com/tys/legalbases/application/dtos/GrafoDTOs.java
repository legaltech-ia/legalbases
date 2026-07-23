package com.tys.legalbases.application.dtos;

import java.time.LocalDate;
import java.util.List;

/**
 * DTOs del grafo de fuentes del derecho.
 *
 * @deprecated Replaced by the case-law/precedent domain ({@link com.tys.legalbases.application.service.CaseLawService}).
 * Kept for binary compatibility during the migration; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
public final class GrafoDTOs {

    private GrafoDTOs() {}

    public record NodoRequest(
            String tipo,
            String referencia,
            String vigencia,
            String fichaId,
            String fuenteS3,
            Long nationalNormId
    ) {}

    public record NodoResponse(
            Long id,
            String tipo,
            String referencia,
            String vigencia,
            String fichaId,
            String fuenteS3,
            Long nationalNormId
    ) {}

    public record AristaRequest(
            String referenciaOrigen,
            String referenciaDestino,
            String relacion,
            LocalDate vigenteDesde
    ) {}

    public record RelacionView(
            String relacion,
            Long nodoId,
            String referencia,
            String vigencia
    ) {}

    public record Afectacion(
            String origen,
            String relacion,
            String destino,
            Integer nivel
    ) {}

    /**
     * La "norma enriquecida": el nodo + su vigencia + quién lo afecta y a
     * quién afecta. Es la vista que consumen los agentes antes de citar.
     */
    public record NormaEnriquecida(
            NodoResponse nodo,
            List<RelacionView> afectadaPor,
            List<RelacionView> afectaA,
            List<Afectacion> cadenaDeAfectaciones
    ) {}
}
