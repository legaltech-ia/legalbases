package com.tys.legalbases.knowledge;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** El catálogo de tipologías del cerebro activo, que alimenta tanto el formulario como el prompt. */
@RestController
public class CaseTypeCatalogController {

    private final CaseTypeCatalogService catalogService;

    public CaseTypeCatalogController(CaseTypeCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/api/case-type-catalog")
    public ResponseEntity<List<CaseTypeCatalogEntry>> catalog(@RequestParam String brainId) {
        return catalogService.catalogFor(brainId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
