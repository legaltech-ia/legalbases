package com.tys.legalbases.domain.model.repository;

import com.tys.legalbases.domain.model.entity.JurisprudenciaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface JurisprudenciaRepository extends JpaRepository<JurisprudenciaEntity, Long> {

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE LOWER(j.temaPrincipal) LIKE LOWER(CONCAT('%', :tema, '%'))")
    List<JurisprudenciaEntity> findByTema(@Param("tema") String tema);

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE j.corte = :corte")
    List<JurisprudenciaEntity> findByCorte(@Param("corte") String corte);

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE j.corte = :corte AND LOWER(j.temaPrincipal) LIKE LOWER(CONCAT('%', :tema, '%'))")
    List<JurisprudenciaEntity> findByCorteAndTema(@Param("corte") String corte, @Param("tema") String tema);

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE j.fecha >= :desde AND j.fecha <= :hasta")
    List<JurisprudenciaEntity> findByFechaBetween(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE j.corte = :corte AND j.fecha >= :desde AND j.fecha <= :hasta")
    List<JurisprudenciaEntity> findByCorteAndFechaBetween(@Param("corte") String corte, @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE LOWER(j.temaPrincipal) LIKE LOWER(CONCAT('%', :tema, '%')) AND j.fecha >= :desde")
    List<JurisprudenciaEntity> findByTemaAndFechaDesde(@Param("tema") String tema, @Param("desde") LocalDateTime desde);

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE j.radicado = :radicado")
    JurisprudenciaEntity findByRadicado(@Param("radicado") String radicado);

    @Query("SELECT j FROM JurisprudenciaEntity j WHERE LOWER(j.temaPrincipal) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.resumen) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.textoCompleto) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<JurisprudenciaEntity> fullTextSearch(@Param("query") String query);
}
