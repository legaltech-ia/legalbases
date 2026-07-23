package com.tys.legalbases.domain.model.repository;

import com.tys.legalbases.domain.model.entity.NodoJuridicoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * @deprecated Replaced by the case-law/precedent domain ({@link com.tys.legalbases.application.service.CaseLawService}).
 * Kept for binary compatibility during the migration; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
public interface NodoJuridicoRepository extends JpaRepository<NodoJuridicoEntity, Long> {

    Optional<NodoJuridicoEntity> findByReferenciaIgnoreCase(String referencia);

    List<NodoJuridicoEntity> findByReferenciaContainingIgnoreCase(String referencia);

    /**
     * Cadena transitiva de afectaciones que llegan a un nodo: qué normas o
     * sentencias lo derogan, modifican o condicionan, directa o indirectamente.
     * Recorre el grafo hacia atrás con CTE recursiva (máx. 5 niveles).
     */
    @Query(value = """
            WITH RECURSIVE afectaciones AS (
                SELECT a.origen_id, a.destino_id, a.relacion, 1 AS nivel
                FROM legal_bases.aristas_juridicas a
                WHERE a.destino_id = :nodoId
                  AND a.relacion IN ('deroga', 'modifica', 'condiciona')
                UNION ALL
                SELECT a2.origen_id, a2.destino_id, a2.relacion, af.nivel + 1
                FROM legal_bases.aristas_juridicas a2
                JOIN afectaciones af ON a2.destino_id = af.origen_id
                WHERE af.nivel < 5
                  AND a2.relacion IN ('deroga', 'modifica', 'condiciona')
            )
            SELECT n.referencia AS origen, af.relacion AS relacion,
                   d.referencia AS destino, af.nivel AS nivel
            FROM afectaciones af
            JOIN legal_bases.nodos_juridicos n ON n.id = af.origen_id
            JOIN legal_bases.nodos_juridicos d ON d.id = af.destino_id
            ORDER BY af.nivel
            """, nativeQuery = true)
    List<AfectacionProjection> cadenaDeAfectaciones(@Param("nodoId") Long nodoId);

    interface AfectacionProjection {
        String getOrigen();
        String getRelacion();
        String getDestino();
        Integer getNivel();
    }
}
