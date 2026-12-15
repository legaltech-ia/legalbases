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

/** Lets an inspector override the sistema/oficina plantilla for one documento by writing directly to knowledge_nodes (outside the file-backed OKF sync — see KnowledgeGraphSyncService, which never touches these rows since their sourceKey has no matching bundle file). */
@Service
@RequiredArgsConstructor
public class InspectorTemplateService {

    private static final String BRAIN_ID = "derecho-policia-convivencia";
    private static final String CONCEPT_TYPE = "formato";

    /** La forma que escribe {@link Coordinates#of}: vive bajo workspaces/ y no tiene fichero detrás. */
    private static final Pattern OVERRIDE_SOURCE_KEY = Pattern.compile(
            "^workspaces/[^/]+/instancias/[^/]+/inspectores/[^/]+/formatos/[^/]+/.+");

    private final KnowledgeNodeRepository repository;

    /** Lo que escribe esta clase no lo puede podar el barrido del bundle: no hay fichero que echar en falta. */
    static boolean isInspectorOverride(String sourceKey) {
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
        entity.setBrainId(BRAIN_ID);
        entity.setWorkspaceType(workspaceId);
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

    private static Optional<Coordinates> coordinatesOf(
            String documentKey, String workspaceId, String instanceId, String inspectorId) {
        return Strings.firstNonBlank(workspaceId)
                .flatMap(ws -> Strings.firstNonBlank(instanceId)
                        .flatMap(inst -> Strings.firstNonBlank(inspectorId)
                                .map(insp -> Coordinates.of(documentKey, ws, inst, insp))));
    }

    private static ResponseStatusException missingParams() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspaceId, instanceId and inspectorId are all required");
    }

    private record Coordinates(String sourceKey, String conceptId) {
        static Coordinates of(String documentKey, String workspaceId, String instanceId, String inspectorId) {
            String sourceKey = "workspaces/%s/instancias/%s/inspectores/%s/formatos/%s/index.md"
                    .formatted(workspaceId, instanceId, inspectorId, documentKey);
            String conceptId = sanitize("%s-%s-%s-formato-%s".formatted(workspaceId, instanceId, inspectorId, documentKey));
            return new Coordinates(sourceKey, conceptId);
        }

        private static String sanitize(String raw) {
            return raw.toLowerCase().replaceAll("[^a-z0-9-]+", "-");
        }
    }
}
