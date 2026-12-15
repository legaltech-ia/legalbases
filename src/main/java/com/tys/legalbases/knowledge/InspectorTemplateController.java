package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inspector-templates")
@RequiredArgsConstructor
public class InspectorTemplateController {

    // Sin oficina el playbook es de la persona: workspace e instancia dejan de ser obligatorios.

    private final InspectorTemplateService inspectorTemplateService;

    @PutMapping("/{documentKey}")
    public ResponseEntity<KnowledgeNodeEntity> upsert(
            @PathVariable String documentKey,
            @RequestParam(required = false) String workspaceId,
            @RequestParam(required = false) String instanceId,
            @RequestParam String inspectorId,
            @RequestBody InspectorTemplateRequest request) {
        return ResponseEntity.ok(inspectorTemplateService.upsert(documentKey, workspaceId, instanceId, inspectorId, request));
    }

    @DeleteMapping("/{documentKey}")
    public ResponseEntity<Void> delete(
            @PathVariable String documentKey,
            @RequestParam(required = false) String workspaceId,
            @RequestParam(required = false) String instanceId,
            @RequestParam String inspectorId) {
        inspectorTemplateService.delete(documentKey, workspaceId, instanceId, inspectorId);
        return ResponseEntity.noContent().build();
    }
}
