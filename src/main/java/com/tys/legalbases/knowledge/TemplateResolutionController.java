package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class TemplateResolutionController {

    private final TemplateResolutionService templateResolutionService;

    @GetMapping("/api/template-resolution")
    public ResponseEntity<List<TemplateResolution>> resolve(
            @RequestParam(required = false) String workspaceId,
            @RequestParam(required = false) String instanceId,
            @RequestParam(required = false) String inspectorId) {
        return ResponseEntity.ok(templateResolutionService.resolveAll(workspaceId, instanceId, inspectorId));
    }
}
