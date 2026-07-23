package com.tys.legalbases.domain.model.repository;

import com.tys.legalbases.domain.model.entity.AristaJuridicaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * @deprecated Replaced by the case-law/precedent domain ({@link com.tys.legalbases.application.service.CaseLawService}).
 * Kept for binary compatibility during the migration; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
public interface AristaJuridicaRepository extends JpaRepository<AristaJuridicaEntity, Long> {

    List<AristaJuridicaEntity> findByOrigenId(Long origenId);

    List<AristaJuridicaEntity> findByDestinoId(Long destinoId);

    boolean existsByOrigenIdAndDestinoIdAndRelacion(Long origenId, Long destinoId, String relacion);
}
