package com.tys.legalbases.infrastructure.controller;

import com.tys.legalbases.application.dtos.GrafoDTOs.*;
import com.tys.legalbases.application.service.GrafoNormativoService;
import com.tys.legalbases.util.AppConstants;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Grafo de fuentes del derecho. Consumidores: el agente curador (escritura)
 * y el retrieval de los agentes (lectura de vigencia / norma enriquecida).
 *
 * @deprecated Replaced by the case-law/precedent domain ({@link com.tys.legalbases.application.service.CaseLawService}).
 * Kept for binary compatibility during the migration; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
@RestController
@RequestMapping(AppConstants.API_NATIONAL_NORMS_BASE_PATH + "/grafo")
@RequiredArgsConstructor
public class GrafoNormativoController {

    private final GrafoNormativoService grafoService;

    @PostMapping("/nodos")
    public ResponseEntity<NodoResponse> crearNodo(@RequestBody NodoRequest request) {
        return ResponseEntity.ok(grafoService.crearNodo(request));
    }

    @GetMapping("/nodos")
    public ResponseEntity<List<NodoResponse>> buscarNodos(@RequestParam("referencia") String referencia) {
        return ResponseEntity.ok(grafoService.buscarNodos(referencia));
    }

    @GetMapping("/nodos/{id}/enriquecida")
    public ResponseEntity<NormaEnriquecida> normaEnriquecida(@PathVariable("id") Long id) {
        return ResponseEntity.ok(grafoService.normaEnriquecida(id));
    }

    @PostMapping("/aristas")
    public ResponseEntity<NormaEnriquecida> crearArista(@RequestBody AristaRequest request) {
        return ResponseEntity.ok(grafoService.crearArista(request));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String, String>> notFound(EntityNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
    }
}
