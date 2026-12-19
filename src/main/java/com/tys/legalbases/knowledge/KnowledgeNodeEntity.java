package com.tys.legalbases.knowledge;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Hot execution mirror of one OKF bundle artifact. The bundle file is the
 * editing source of truth; runtime reads go through this row (cached).
 */
@Entity
@Table(name = "knowledge_nodes")
@Getter
@Setter
public class KnowledgeNodeEntity {

    /**
     * La unicidad de la tabla es el par (workspace_type, concept_id); la identidad de JPA es
     * solo el concepto. El desajuste muerde por los dos lados:
     *
     * <p><b>Al escribir</b> por la entidad, dos oficinas con el mismo concept_id se FUSIONAN
     * en vez de separarse — ver {@code KnowledgeNodeMigrationTest#twoOfficesSharingAConceptIdOverwriteEachOtherThroughJpa}.
     *
     * <p><b>Al leer</b>, si las dos filas llegan a existir —la PK las permite, y
     * {@code V3__copy_inspector_overrides.sql} es un escritor capaz de crearlas— entonces
     * {@code findById(conceptId)} no fusiona: lanza excepcion por resultado no unico, y se
     * cae con ella {@code GET /api/knowledge-nodes/{conceptId}}, {@link KnowledgeNodeQueryService}
     * y el sync entero. Ver {@code KnowledgeNodeMigrationTest#twoOfficesCanHoldTheSameConceptId}.
     */
    @Id
    @Column(name = "concept_id", length = 255)
    private String conceptId;

    @Column(name = "title", length = 255, nullable = false)
    private String title;

    @Column(name = "concept_type", length = 50, nullable = false)
    private String conceptType;

    @Column(name = "brain_id", length = 100, nullable = false)
    private String brainId;

    @Column(name = "workspace_type", length = 100, nullable = false)
    private String workspaceType;

    @Column(name = "ia_enabled", nullable = false)
    private Boolean iaEnabled = Boolean.FALSE;

    @Column(name = "last_verified")
    private LocalDate lastVerified;

    @Column(name = "version", length = 10)
    private String version;

    @Column(name = "metadata_config", columnDefinition = "JSONB", nullable = false)
    @JdbcTypeCode(SqlTypes.JSON)
    private String metadataConfig = "{}";

    @Column(name = "document_body", columnDefinition = "TEXT")
    private String documentBody;

    @Column(name = "links_to", columnDefinition = "JSONB", nullable = false)
    @JdbcTypeCode(SqlTypes.JSON)
    private String linksTo = "[]";

    @Column(name = "source_key", length = 500, nullable = false)
    private String sourceKey;

    @Column(name = "synced_at", nullable = false)
    private LocalDateTime syncedAt = LocalDateTime.now();
}
