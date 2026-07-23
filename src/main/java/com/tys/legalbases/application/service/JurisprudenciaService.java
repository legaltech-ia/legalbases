package com.tys.legalbases.application.service;

import com.tys.legalbases.application.dtos.JurisprudenciaDTO;
import com.tys.legalbases.application.mappers.JurisprudenciaMapper;
import com.tys.legalbases.domain.model.entity.JurisprudenciaEntity;
import com.tys.legalbases.domain.model.entity.PrecedentRelation;
import com.tys.legalbases.domain.model.repository.JurisprudenciaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class JurisprudenciaService {

    private final JurisprudenciaRepository jurisprudenciaRepository;
    private final JurisprudenciaMapper jurisprudenciaMapper;

    @Transactional(readOnly = true)
    public List<JurisprudenciaDTO> findAll() {
        return jurisprudenciaMapper.toDtoList(jurisprudenciaRepository.findAll());
    }

    @Transactional(readOnly = true)
    public Optional<JurisprudenciaDTO> findById(Long id) {
        return jurisprudenciaRepository.findById(id)
                .map(jurisprudenciaMapper::toDto);
    }

    @Transactional(readOnly = true)
    public Optional<JurisprudenciaDTO> findByRadicado(String radicado) {
        return Optional.ofNullable(jurisprudenciaRepository.findByRadicado(radicado))
                .map(jurisprudenciaMapper::toDto);
    }

    @Transactional(readOnly = true)
    public List<JurisprudenciaDTO> findByTema(String tema) {
        return jurisprudenciaMapper.toDtoList(jurisprudenciaRepository.findByTema(tema));
    }

    @Transactional(readOnly = true)
    public List<JurisprudenciaDTO> findByCorte(String corte) {
        return jurisprudenciaMapper.toDtoList(jurisprudenciaRepository.findByCorte(corte));
    }

    @Transactional(readOnly = true)
    public List<JurisprudenciaDTO> findByCorteAndTema(String corte, String tema) {
        return jurisprudenciaMapper.toDtoList(jurisprudenciaRepository.findByCorteAndTema(corte, tema));
    }

    @Transactional(readOnly = true)
    public List<JurisprudenciaDTO> findByFechaBetween(LocalDateTime desde, LocalDateTime hasta) {
        return jurisprudenciaMapper.toDtoList(jurisprudenciaRepository.findByFechaBetween(desde, hasta));
    }

    @Transactional(readOnly = true)
    public List<JurisprudenciaDTO> fullTextSearch(String query) {
        return jurisprudenciaMapper.toDtoList(jurisprudenciaRepository.fullTextSearch(query));
    }

    public JurisprudenciaDTO save(JurisprudenciaDTO dto) {
        var entity = jurisprudenciaMapper.toEntity(dto);
        var saved = jurisprudenciaRepository.save(entity);
        log.debug("Saved jurisprudencia: {} - {}", saved.getCorte(), saved.getRadicado());
        return jurisprudenciaMapper.toDto(saved);
    }

    public void saveAll(List<JurisprudenciaDTO> dtos) {
        var entities = jurisprudenciaMapper.toEntityList(dtos);
        jurisprudenciaRepository.saveAll(entities);
        log.debug("Batch saved {} jurisprudencia records", dtos.size());
    }

    public void addPrecedentRelation(Long origenId, Long destinoId, String tipoRelacion, String contexto) {
        var origen = jurisprudenciaRepository.findById(origenId)
                .orElseThrow(() -> new IllegalArgumentException("Jurisprudencia origen not found: " + origenId));
        var destino = jurisprudenciaRepository.findById(destinoId)
                .orElseThrow(() -> new IllegalArgumentException("Jurisprudencia destino not found: " + destinoId));

        var relation = PrecedentRelation.builder()
                .jurisprudenciaOrigen(origen)
                .jurisprudenciaDestino(destino)
                .tipoRelacion(tipoRelacion)
                .contexto(contexto)
                .build();

        origen.getPrecedentesSalientes().add(relation);
        jurisprudenciaRepository.save(origen);
        log.debug("Added precedent relation: {} -> {} ({})", origen.getRadicado(), destino.getRadicado(), tipoRelacion);
    }

    public void deleteById(Long id) {
        jurisprudenciaRepository.deleteById(id);
        log.debug("Deleted jurisprudencia: {}", id);
    }
}
