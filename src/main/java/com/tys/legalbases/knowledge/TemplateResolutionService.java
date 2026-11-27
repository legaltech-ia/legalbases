package com.tys.legalbases.knowledge;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

// Read-only: KnowledgeGraphSyncService is the only writer of knowledge_nodes; this only resolves the inspector→oficina→sistema override cascade.
@Service
@RequiredArgsConstructor
public class TemplateResolutionService {

    /**
     * Documentos que el despacho puede personalizar en Configuración (fixed contract list —
     * not parsed from rol-profesional.yaml; YAGNI). NO es solo el flujo comparendo pese al
     * nombre anterior de esta constante — reconciliado 2026-09-02 contra las plantillas OKF
     * reales (docs/MAESTRO.md §7.8): faltaban acta-conmutacion y acta-pronto-pago, que sí
     * tienen plantilla sistema y generador TS listos. fallo-querella queda deliberadamente
     * fuera: usa el renderizador StructuredTemplate (usePlantilla), no el generador
     * DocumentoLegal que esta lista asume para la vista previa — necesita su propio ítem de
     * checklist cuando se aborde.
     */
    static final List<String> PERSONALIZABLE_DOCUMENT_KEYS = List.of(
            "auto-avoca-cita-audiencia",
            "auto-decreta-pruebas-suspende",
            "auto-inasistencia",
            "fallo-comparendo",
            "declaracion-testigo",
            "constancia-incumplimiento-pronto-pago",
            "constancia-incumplimiento-actividad-pedagogica",
            "acta-firmeza",
            "acta-conmutacion",
            "acta-pronto-pago"
    );

    static final String MEMBRETE_KEY = "membrete";
    private static final String SISTEMA_PLANTILLAS_PREFIX = "rol/inspector-policia/plantillas/";

    private final KnowledgeNodeRepository repository;

    // Sistema plantillas are expected seeded for these documentos; unresolved keys are omitted, membrete legitimately so.
    public List<TemplateResolution> resolveAll(String workspaceId, String instanceId, String inspectorId) {
        return Stream.concat(
                        PERSONALIZABLE_DOCUMENT_KEYS.stream()
                                .map(documentKey -> resolveDocument(documentKey, workspaceId, instanceId, inspectorId)),
                        Stream.of(resolveMembrete(workspaceId, instanceId, inspectorId)))
                .flatMap(Optional::stream)
                .toList();
    }

    // El punto de entrada de una sola clave; misma cascada que resolveAll.
    public Optional<TemplateResolution> resolveDocument(
            String documentKey, String workspaceId, String instanceId, String inspectorId) {
        String suffix = "formatos/" + documentKey + "/";
        return Stream.of(
                        inspectorCandidate(documentKey, workspaceId, instanceId, inspectorId, suffix),
                        oficinaCandidate(documentKey, workspaceId, suffix),
                        Optional.of(sistemaCandidate(documentKey)))
                .flatMap(Optional::stream)
                .map(Candidate::resolve)
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<TemplateResolution> resolveMembrete(String workspaceId, String instanceId, String inspectorId) {
        String suffix = "membrete/";
        return Stream.of(
                        inspectorCandidate(MEMBRETE_KEY, workspaceId, instanceId, inspectorId, suffix),
                        oficinaCandidate(MEMBRETE_KEY, workspaceId, suffix))
                .flatMap(Optional::stream)
                .map(Candidate::resolve)
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<Candidate> inspectorCandidate(
            String documentKey, String workspaceId, String instanceId, String inspectorId, String suffix) {
        return Strings.firstNonBlank(workspaceId)
                .flatMap(ws -> Strings.firstNonBlank(instanceId)
                        .flatMap(inst -> Strings.firstNonBlank(inspectorId)
                                .map(insp -> new Candidate(documentKey, "inspector", () -> repository
                                        .findBySourceKeyStartingWith("workspaces/%s/instancias/%s/inspectores/%s/%s"
                                                .formatted(ws, inst, insp, suffix))
                                        .stream().findFirst()))));
    }

    private Optional<Candidate> oficinaCandidate(String documentKey, String workspaceId, String suffix) {
        return Strings.firstNonBlank(workspaceId)
                .map(ws -> new Candidate(documentKey, "oficina", () -> repository
                        .findBySourceKeyStartingWith("workspaces/%s/%s".formatted(ws, suffix))
                        .stream().findFirst()));
    }

    private Candidate sistemaCandidate(String documentKey) {
        return new Candidate(documentKey, "sistema",
                () -> repository.findBySourceKey(SISTEMA_PLANTILLAS_PREFIX + documentKey + ".yaml"));
    }

    private record Candidate(String documentKey, String level, Supplier<Optional<KnowledgeNodeEntity>> lookup) {
        Optional<TemplateResolution> resolve() {
            return lookup.get()
                    .map(node -> new TemplateResolution(documentKey, node.getConceptId(), node.getSourceKey(), level));
        }
    }
}
