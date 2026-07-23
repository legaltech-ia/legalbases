package com.tys.legalbases.application.dtos;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @deprecated Replaced by the case-law/precedent domain ({@link com.tys.legalbases.application.service.CaseLawService}).
 * Kept for binary compatibility during the migration; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
public record LegalBaseSaveDto(
        Long id,
        String title,
        String description,
        String type,
        LocalDateTime publishedAt,
        String sourceUrl,
        List<NationalNormArticleDTO> articles
) {
}
