package com.tys.legalbases.knowledge;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** One bundle artifact parsed into the shape KnowledgeNodeEntity stores. Domain-agnostic. */
public record ParsedArtifact(
        String conceptId,
        String title,
        String conceptType,
        String brainId,
        String workspaceType,
        boolean iaEnabled,
        LocalDate lastVerified,
        String version,
        Map<String, Object> metadataConfig,
        String documentBody,
        List<Map<String, Object>> linksTo
) {
}
