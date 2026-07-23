package com.tys.legalbases.infrastructure.external.dtos;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @deprecated External norm-source integration is moving to the legaltech-tools
 * service (see /api/tools/norm-sources) so tools can scale independently.
 * Kept for binary compatibility; do not add new usages.
 */
@Deprecated(since = "normative-graph-cleanup", forRemoval = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DatosGovCoNormDTO {

    private String titulo;
    private String descripcion;
    private String tipo;
    @JsonProperty("fecha")
    private String fechaPublicacion; // Will need to be parsed to OffsetDateTime
    @JsonProperty("url")
    private String urlFuente;
}
