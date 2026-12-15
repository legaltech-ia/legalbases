package com.tys.legalbases.knowledge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tys.legalbases.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Resolves a microsite hostname to its workspace context: the first host label is matched
 * against workspace-config nodes (explicit "subdomain" metadata wins, else slugged workspace id).
 * Identity is read from metadata_config (oficina_id, brain_ref) first, entity columns as fallback.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceContextService {

    private final KnowledgeNodeRepository repository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Cacheable(cacheNames = CacheConfig.WORKSPACE_CONTEXT, key = "#host")
    public Optional<WorkspaceContextDTO> resolveByHost(String host) {
        if (host == null || host.isBlank()) {
            return Optional.empty();
        }
        String label = host.toLowerCase().split("\\.")[0].replaceAll("[^a-z0-9]", "");

        List<KnowledgeNodeEntity> matches = repository.findByConceptType("workspace-config").stream()
                .filter(node -> {
                    Map<?, ?> metadata = readMetadata(node);
                    String explicitSubdomain = stringValue(metadata, "subdomain");
                    String workspaceId = workspaceId(node, metadata);
                    return label.equals(explicitSubdomain) || label.equals(slug(workspaceId));
                })
                .collect(Collectors.toList());

        if (matches.size() > 1) {
            String conceptIds = matches.stream()
                    .map(KnowledgeNodeEntity::getConceptId)
                    .collect(Collectors.joining(", "));
            log.warn("Multiple workspace-config nodes matched subdomain '{}' for host '{}': [{}]. Picking one deterministically.",
                    label, host, conceptIds);
        }

        return matches.stream()
                .sorted(Comparator.comparing(KnowledgeNodeEntity::getConceptId))
                .findFirst()
                .map(node -> {
                    Map<?, ?> metadata = readMetadata(node);
                    String workspaceId = workspaceId(node, metadata);
                    String brainId = firstNonBlank(stringValue(metadata, "brain_ref"), node.getBrainId());
                    return new WorkspaceContextDTO(workspaceId, brainId, node.getTitle(), workspaceId);
                });
    }

    private String workspaceId(KnowledgeNodeEntity node, Map<?, ?> metadata) {
        return firstNonBlank(stringValue(metadata, "oficina_id"), node.getWorkspaceType());
    }

    private Map<?, ?> readMetadata(KnowledgeNodeEntity node) {
        try {
            return objectMapper.readValue(node.getMetadataConfig(), Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String stringValue(Map<?, ?> metadata, String key) {
        Object value = metadata.get(key);
        return value == null ? null : String.valueOf(value).toLowerCase();
    }

    private String slug(String value) {
        return value == null ? "" : value.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    private String firstNonBlank(String... candidates) {
        return Strings.firstNonBlank(candidates).orElse(null);
    }
}
