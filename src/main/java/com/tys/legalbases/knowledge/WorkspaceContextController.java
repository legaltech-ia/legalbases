package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class WorkspaceContextController {

    private final WorkspaceContextService workspaceContextService;

    @GetMapping("/api/workspace-context")
    public ResponseEntity<WorkspaceContextDTO> resolve(@RequestParam String host) {
        return workspaceContextService.resolveByHost(host)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
