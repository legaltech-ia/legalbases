package com.tys.legalbases.knowledge;

import com.tys.legalbases.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Lets a person override the sistema/oficina plantilla for one documento by writing directly to
 * knowledge_nodes (outside the file-backed OKF sync — see KnowledgeGraphSyncService, which never
 * touches these rows since their sourceKey has no matching bundle file).
 *
 * <p>Con oficina la coordenada es la del inspector dentro de su instancia; sin ella, la de la
 * persona a secas, que es el caso del abogado que no pertenece a ningún despacho.
 */
@Service
@RequiredArgsConstructor
public class InspectorTemplateService {

    // TODO sellar el cerebro que declara el workspace y no este literal: un juzgado no es policia.
    private static final String WORKSPACE_BRAIN_ID = "derecho-policia-convivencia";
    private static final String CONCEPT_TYPE = "formato";

    /** El centinela que la V2 declaro para lo que no cuelga de ninguna oficina; ya esta en la tabla. */
    private static final String NO_OFFICE = "global";

    /** Las dos formas que escribe {@link Coordinates}: ninguna tiene fichero detrás. */
    private static final Pattern OVERRIDE_SOURCE_KEY = Pattern.compile(
            "^workspaces/[^/]+/instancias/[^/]+/inspectores/[^/]+/formatos/[^/]+/.+"
            + "|^people/[^/]+/formatos/[^/]+/.+");

    private final KnowledgeNodeRepository repository;

    /** Lo que escribe esta clase no lo puede podar el barrido del bundle: no hay fichero que echar en falta. */
    static boolean isPersonalOverride(String sourceKey) {
        return OVERRIDE_SOURCE_KEY.matcher(sourceKey).matches();
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.KNOWLEDGE_NODES, CacheConfig.KNOWLEDGE_NODES_BY_TYPE}, allEntries = true)
    public KnowledgeNodeEntity upsert(
            String documentKey, String workspaceId, String instanceId, String inspectorId, InspectorTemplateRequest request) {
        Coordinates coords = coordinatesOf(documentKey, workspaceId, instanceId, inspectorId)
                .orElseThrow(InspectorTemplateService::missingParams);
        KnowledgeNodeEntity entity = repository.findBySourceKey(coords.sourceKey()).orElseGet(KnowledgeNodeEntity::new);
        entity.setConceptId(coords.conceptId());
        entity.setTitle(Strings.firstNonBlank(request.title()).orElse(documentKey));
        entity.setConceptType(CONCEPT_TYPE);
        entity.setBrainId(coords.brainId());
        entity.setWorkspaceType(coords.workspaceType());
        entity.setDocumentBody(request.content());
        entity.setSourceKey(coords.sourceKey());
        entity.setSyncedAt(LocalDateTime.now());
        return repository.save(entity);
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.KNOWLEDGE_NODES, CacheConfig.KNOWLEDGE_NODES_BY_TYPE}, allEntries = true)
    public long delete(String documentKey, String workspaceId, String instanceId, String inspectorId) {
        Coordinates coords = coordinatesOf(documentKey, workspaceId, instanceId, inspectorId)
                .orElseThrow(InspectorTemplateService::missingParams);
        return repository.deleteBySourceKey(coords.sourceKey());
    }

    /**
     * La identidad manda: sin ella no hay de quién sea el playbook. La oficina es entera o no es
     * —media coordenada escribiría donde nadie pidió—, y cuando no viene, la persona basta.
     */
    private static Optional<Coordinates> coordinatesOf(
            String documentKey, String workspaceId, String instanceId, String personId) {
        return Strings.firstNonBlank(personId)
                .flatMap(person -> switch (officeCoordinateOf(workspaceId, instanceId)) {
                    case COMPLETE -> Optional.of(Coordinates.inWorkspace(documentKey, workspaceId, instanceId, person));
                    case ABSENT -> Optional.of(Coordinates.ofPerson(documentKey, person));
                    case PARTIAL -> Optional.empty();
                });
    }

    private static OfficeCoordinate officeCoordinateOf(String workspaceId, String instanceId) {
        return switch ((int) Stream.of(workspaceId, instanceId)
                .filter(part -> Strings.firstNonBlank(part).isPresent())
                .count()) {
            case 2 -> OfficeCoordinate.COMPLETE;
            case 0 -> OfficeCoordinate.ABSENT;
            default -> OfficeCoordinate.PARTIAL;
        };
    }

    private enum OfficeCoordinate { COMPLETE, PARTIAL, ABSENT }

    private static ResponseStatusException missingParams() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "inspectorId is required; workspaceId and instanceId go together or not at all");
    }

    private record Coordinates(String sourceKey, String conceptId, String brainId, String workspaceType) {

        static Coordinates inWorkspace(String documentKey, String workspaceId, String instanceId, String personId) {
            return new Coordinates(
                    "workspaces/%s/instancias/%s/inspectores/%s/formatos/%s/index.md"
                            .formatted(workspaceId, instanceId, personId, documentKey),
                    sanitize("%s-%s-%s-formato-%s".formatted(workspaceId, instanceId, personId, documentKey)),
                    WORKSPACE_BRAIN_ID,
                    workspaceId);
        }

        /** Sin cerebro: el playbook de una persona no es de ningún área, y prestarle una es la fuga del 10 dic. */
        static Coordinates ofPerson(String documentKey, String personId) {
            return new Coordinates(
                    "people/%s/formatos/%s/index.md".formatted(personId, documentKey),
                    sanitize("persona-%s-formato-%s".formatted(personId, documentKey)),
                    NO_OFFICE,
                    NO_OFFICE);
        }

        private static String sanitize(String raw) {
            return raw.toLowerCase().replaceAll("[^a-z0-9-]+", "-");
        }
    }
}
