package com.tys.legalbases.domain.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Nodo del grafo de fuentes del derecho: una ley, un artículo, un decreto,
 * una sentencia o un concepto. La vigencia vive aquí y es la que consultan
 * los agentes antes de citar cualquier norma.
 *
 * @deprecated Replaced by the case-law/precedent domain ({@link com.tys.legalbases.application.service.CaseLawService}).
 * Kept for binary compatibility during the migration; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
@Entity
@Table(name = "nodos_juridicos", uniqueConstraints = {
        @UniqueConstraint(name = "uk_nodo_referencia", columnNames = "referencia")
})
@Getter
@Setter
public class NodoJuridicoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ley | articulo | decreto | sentencia | concepto */
    @Column(nullable = false, length = 30)
    private String tipo;

    /** Ej: "Ley 1801 de 2016, art. 27" | "C-282 de 2017" */
    @Column(nullable = false, length = 300)
    private String referencia;

    /** vigente | modificado | derogado | condicionado */
    @Column(nullable = false, length = 30)
    private String vigencia = "vigente";

    /** Puntero a la ficha destilada en el corpus vectorial (servicio legal). */
    @Column(name = "ficha_id", length = 100)
    private String fichaId;

    /** Documento original en S3. */
    @Column(name = "fuente_s3", columnDefinition = "TEXT")
    private String fuenteS3;

    /** Enlace opcional a la norma registrada en national_norms. */
    @Column(name = "national_norm_id")
    private Long nationalNormId;
}
