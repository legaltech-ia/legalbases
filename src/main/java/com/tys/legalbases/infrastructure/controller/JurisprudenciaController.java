package com.tys.legalbases.infrastructure.controller;

import com.tys.legalbases.application.dtos.JurisprudenciaDTO;
import com.tys.legalbases.application.service.JurisprudenciaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/jurisprudencia")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class JurisprudenciaController {

    private final JurisprudenciaService jurisprudenciaService;

    @GetMapping
    public ResponseEntity<List<JurisprudenciaDTO>> findAll() {
        return ResponseEntity.ok(jurisprudenciaService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<JurisprudenciaDTO> findById(@PathVariable Long id) {
        return jurisprudenciaService.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/radicado/{radicado}")
    public ResponseEntity<JurisprudenciaDTO> findByRadicado(@PathVariable String radicado) {
        return jurisprudenciaService.findByRadicado(radicado)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/tema")
    public ResponseEntity<List<JurisprudenciaDTO>> findByTema(@RequestParam String tema) {
        return ResponseEntity.ok(jurisprudenciaService.findByTema(tema));
    }

    @GetMapping("/corte/{corte}")
    public ResponseEntity<List<JurisprudenciaDTO>> findByCorte(@PathVariable String corte) {
        return ResponseEntity.ok(jurisprudenciaService.findByCorte(corte));
    }

    @GetMapping("/corte/{corte}/tema")
    public ResponseEntity<List<JurisprudenciaDTO>> findByCorteAndTema(
            @PathVariable String corte,
            @RequestParam String tema
    ) {
        return ResponseEntity.ok(jurisprudenciaService.findByCorteAndTema(corte, tema));
    }

    @GetMapping("/fecha")
    public ResponseEntity<List<JurisprudenciaDTO>> findByFechaBetween(
            @RequestParam LocalDateTime desde,
            @RequestParam LocalDateTime hasta
    ) {
        return ResponseEntity.ok(jurisprudenciaService.findByFechaBetween(desde, hasta));
    }

    @GetMapping("/buscar")
    public ResponseEntity<List<JurisprudenciaDTO>> fullTextSearch(@RequestParam String q) {
        return ResponseEntity.ok(jurisprudenciaService.fullTextSearch(q));
    }

    @PostMapping
    public ResponseEntity<JurisprudenciaDTO> save(@RequestBody JurisprudenciaDTO dto) {
        return ResponseEntity.ok(jurisprudenciaService.save(dto));
    }

    @PostMapping("/batch")
    public ResponseEntity<Void> saveAll(@RequestBody List<JurisprudenciaDTO> dtos) {
        jurisprudenciaService.saveAll(dtos);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{origenId}/precedente/{destinoId}")
    public ResponseEntity<Void> addPrecedentRelation(
            @PathVariable Long origenId,
            @PathVariable Long destinoId,
            @RequestParam String tipoRelacion,
            @RequestParam(required = false) String contexto
    ) {
        jurisprudenciaService.addPrecedentRelation(origenId, destinoId, tipoRelacion, contexto);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable Long id) {
        jurisprudenciaService.deleteById(id);
        return ResponseEntity.ok().build();
    }
}
