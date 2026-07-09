package com.tys.legalbases.domain.model.repository;

import com.tys.legalbases.domain.model.entity.AristaJuridicaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AristaJuridicaRepository extends JpaRepository<AristaJuridicaEntity, Long> {

    List<AristaJuridicaEntity> findByOrigenId(Long origenId);

    List<AristaJuridicaEntity> findByDestinoId(Long destinoId);

    boolean existsByOrigenIdAndDestinoIdAndRelacion(Long origenId, Long destinoId, String relacion);
}
