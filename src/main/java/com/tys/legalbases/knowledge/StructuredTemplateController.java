package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * La plantilla con su estructura, para que el cliente la llene y la renderice.
 *
 * <p>Llego de legalcase el 27 nov 2026 con el resto de las lecturas OKF: es contenido del
 * bundle, no dato de caso. No recibe {@code sessionid} ni {@code caseId} ni pasa por
 * {@code CaseAccessResolver}; el {@code /{conceptId}/render}, que si los recibe, se queda
 * en legalcase.
 *
 * <p>Va por {@code documentKey} y no por {@code conceptId} porque pasa por la misma
 * cascada inspector-oficina-sistema que {@code /api/template-resolution}: asi un despacho
 * puede seguir sobrescribiendo la plantilla OKF con la suya sin que este endpoint la
 * ignore. La ruta se mantiene igual que la de legalcase a proposito: lo unico que cambia
 * para quien la consume es a que servicio pregunta.
 */
@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class StructuredTemplateController {

    private final TemplateResolutionService templateResolutionService;
    private final KnowledgeNodeQueryService queryService;
    private final TemplateYamlParser templateParser;

    @GetMapping("/{documentKey}/plantilla")
    public ResponseEntity<StructuredTemplate> structuredTemplate(
            @PathVariable String documentKey,
            @RequestParam(required = false) String workspaceId,
            @RequestParam(required = false) String instanceId,
            @RequestParam(required = false) String inspectorId) {
        return templateResolutionService.resolveDocument(documentKey, workspaceId, instanceId, inspectorId)
                .flatMap(resolution -> queryService.findByConceptId(resolution.resolvedConceptId()))
                .map(node -> ResponseEntity.ok(templateParser.parse(node.getDocumentBody())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
