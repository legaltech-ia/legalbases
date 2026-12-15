package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class KnowledgeNodeController {

    private final KnowledgeNodeQueryService queryService;
    private final KnowledgeGraphSyncService syncService;

    @PostMapping("/api/knowledge-graph/sync")
    public ResponseEntity<SyncResult> triggerSync() {
        // Sin recarga de maquinas de estado: esas viven en legalcase, que sincroniza las suyas.
        return ResponseEntity.ok(syncService.syncAll());
    }

    @GetMapping("/api/knowledge-nodes/brains")
    public ResponseEntity<List<String>> getBrains() {
        return ResponseEntity.ok(queryService.findKnownBrainIds());
    }

    @GetMapping("/api/knowledge-nodes")
    public ResponseEntity<List<KnowledgeNodeEntity>> getByBrain(@RequestParam String brainId) {
        return ResponseEntity.ok(queryService.findByBrain(brainId));
    }

    @GetMapping("/api/knowledge-nodes/{conceptId}")
    public ResponseEntity<KnowledgeNodeEntity> get(@PathVariable String conceptId) {
        return queryService.findByConceptId(conceptId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
