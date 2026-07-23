package com.tys.legalbases.application.service;

import com.tys.legalbases.application.dtos.GrafoDTOs.*;
import com.tys.legalbases.domain.model.entity.AristaJuridicaEntity;
import com.tys.legalbases.domain.model.entity.NodoJuridicoEntity;
import com.tys.legalbases.domain.model.repository.AristaJuridicaRepository;
import com.tys.legalbases.domain.model.repository.NodoJuridicoRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Grafo de fuentes del derecho. Regla central: crear una arista de
 * deroga/modifica/condiciona actualiza automáticamente la vigencia del nodo
 * destino — la vigencia nunca se edita a mano, la produce el grafo.
 *
 * @deprecated Replaced by the case-law/precedent domain ({@link com.tys.legalbases.application.service.CaseLawService}).
 * Kept for binary compatibility during the migration; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
@Slf4j
@Service
@RequiredArgsConstructor
public class GrafoNormativoService {

    private static final Set<String> TIPOS_NODO =
            Set.of("ley", "articulo", "decreto", "sentencia", "concepto");
    private static final Set<String> RELACIONES =
            Set.of("deroga", "modifica", "interpreta", "condiciona", "cita");

    private final NodoJuridicoRepository nodoRepository;
    private final AristaJuridicaRepository aristaRepository;

    @Transactional
    public NodoResponse crearNodo(NodoRequest request) {
        if (request.tipo() == null || !TIPOS_NODO.contains(request.tipo())) {
            throw new IllegalArgumentException("tipo debe ser uno de " + TIPOS_NODO);
        }
        if (request.referencia() == null || request.referencia().isBlank()) {
            throw new IllegalArgumentException("referencia es obligatoria");
        }
        // Idempotente por referencia: el curador puede reintentar sin duplicar.
        NodoJuridicoEntity nodo = nodoRepository
                .findByReferenciaIgnoreCase(request.referencia().trim())
                .orElseGet(NodoJuridicoEntity::new);

        nodo.setTipo(request.tipo());
        nodo.setReferencia(request.referencia().trim());
        if (request.vigencia() != null) {
            nodo.setVigencia(request.vigencia());
        }
        nodo.setFichaId(request.fichaId());
        nodo.setFuenteS3(request.fuenteS3());
        nodo.setNationalNormId(request.nationalNormId());
        return toResponse(nodoRepository.save(nodo));
    }

    @Transactional
    public NormaEnriquecida crearArista(AristaRequest request) {
        if (request.relacion() == null || !RELACIONES.contains(request.relacion())) {
            throw new IllegalArgumentException("relacion debe ser una de " + RELACIONES);
        }
        NodoJuridicoEntity origen = buscarPorReferencia(request.referenciaOrigen());
        NodoJuridicoEntity destino = buscarPorReferencia(request.referenciaDestino());

        if (!aristaRepository.existsByOrigenIdAndDestinoIdAndRelacion(
                origen.getId(), destino.getId(), request.relacion())) {
            AristaJuridicaEntity arista = new AristaJuridicaEntity();
            arista.setOrigen(origen);
            arista.setDestino(destino);
            arista.setRelacion(request.relacion());
            arista.setVigenteDesde(request.vigenteDesde());
            aristaRepository.save(arista);
        }

        // La vigencia del destino la produce el grafo:
        switch (request.relacion()) {
            case "deroga" -> destino.setVigencia("derogado");
            case "modifica" -> {
                if ("vigente".equals(destino.getVigencia())) {
                    destino.setVigencia("modificado");
                }
            }
            case "condiciona" -> {
                if (!"derogado".equals(destino.getVigencia())) {
                    destino.setVigencia("condicionado");
                }
            }
            default -> { /* interpreta y cita no alteran vigencia */ }
        }
        nodoRepository.save(destino);
        log.info("Arista: {} [{}] {} -> vigencia destino: {}",
                origen.getReferencia(), request.relacion(), destino.getReferencia(), destino.getVigencia());

        return normaEnriquecida(destino.getId());
    }

    @Transactional(readOnly = true)
    public NormaEnriquecida normaEnriquecida(Long nodoId) {
        NodoJuridicoEntity nodo = nodoRepository.findById(nodoId)
                .orElseThrow(() -> new EntityNotFoundException("Nodo " + nodoId + " no existe"));

        List<RelacionView> afectadaPor = aristaRepository.findByDestinoId(nodoId).stream()
                .map(a -> new RelacionView(a.getRelacion(), a.getOrigen().getId(),
                        a.getOrigen().getReferencia(), a.getOrigen().getVigencia()))
                .toList();
        List<RelacionView> afectaA = aristaRepository.findByOrigenId(nodoId).stream()
                .map(a -> new RelacionView(a.getRelacion(), a.getDestino().getId(),
                        a.getDestino().getReferencia(), a.getDestino().getVigencia()))
                .toList();
        List<Afectacion> cadena = nodoRepository.cadenaDeAfectaciones(nodoId).stream()
                .map(p -> new Afectacion(p.getOrigen(), p.getRelacion(), p.getDestino(), p.getNivel()))
                .toList();

        return new NormaEnriquecida(toResponse(nodo), afectadaPor, afectaA, cadena);
    }

    @Transactional(readOnly = true)
    public List<NodoResponse> buscarNodos(String referencia) {
        return nodoRepository.findByReferenciaContainingIgnoreCase(referencia).stream()
                .map(GrafoNormativoService::toResponse)
                .toList();
    }

    private NodoJuridicoEntity buscarPorReferencia(String referencia) {
        if (referencia == null || referencia.isBlank()) {
            throw new IllegalArgumentException("Las referencias de origen y destino son obligatorias");
        }
        return nodoRepository.findByReferenciaIgnoreCase(referencia.trim())
                .orElseThrow(() -> new EntityNotFoundException(
                        "No existe un nodo con referencia '" + referencia + "'. Créalo primero."));
    }

    private static NodoResponse toResponse(NodoJuridicoEntity nodo) {
        return new NodoResponse(nodo.getId(), nodo.getTipo(), nodo.getReferencia(),
                nodo.getVigencia(), nodo.getFichaId(), nodo.getFuenteS3(), nodo.getNationalNormId());
    }
}
