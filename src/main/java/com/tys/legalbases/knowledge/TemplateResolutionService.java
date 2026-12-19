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

    static final String MEMBRETE_KEY = "membrete";
    private static final String SISTEMA_PLANTILLAS_PREFIX = "professional-role/inspector-policia/plantillas/";

    private final KnowledgeNodeRepository repository;
    private final PersonalizableDocumentCatalog personalizableDocuments;

    /**
     * Qué documentos entran lo declara el OKF, no este código — ver
     * {@link PersonalizableDocumentCatalog}. Se espera plantilla de sistema sembrada para
     * cada clave; las que no resuelven se omiten, y el membrete legítimamente.
     */
    public List<TemplateResolution> resolveAll(String workspaceId, String instanceId, String inspectorId) {
        return Stream.concat(
                        personalizableDocuments.documentKeys().stream()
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
                        personCandidate(documentKey, inspectorId, suffix),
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
                        personCandidate(MEMBRETE_KEY, inspectorId, suffix),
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

    /**
     * Lo que la persona escribió sin oficina. Va debajo del nivel de inspector porque la persona
     * dentro de su instancia es más específica que la persona a secas, y encima de la oficina
     * porque sigue siendo suyo. Es el único nivel propio de un abogado sin despacho.
     */
    private Optional<Candidate> personCandidate(String documentKey, String personId, String suffix) {
        return Strings.firstNonBlank(personId)
                .map(person -> new Candidate(documentKey, "persona", () -> repository
                        .findBySourceKeyStartingWith("people/%s/%s".formatted(person, suffix))
                        .stream().findFirst()));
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
