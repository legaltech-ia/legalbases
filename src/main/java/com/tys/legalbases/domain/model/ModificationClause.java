package com.tys.legalbases.domain.model;

/**
 * La relación que un artículo declara sobre otro: «Modifíquese el Artículo 205 de la Ley
 * 1801 de 2016» es {@code ("modifica", "Ley 1801 de 2016", "205")}.
 *
 * <p>{@code relationType} se limita a {@code modifica} y {@code deroga}, que son las dos
 * de {@code LegalGraphService.RELATION_TYPES} que una cláusula de este tipo produce.
 */
public record ModificationClause(
        String relationType,
        String targetNormTitle,
        String targetArticleLabel
) {}
