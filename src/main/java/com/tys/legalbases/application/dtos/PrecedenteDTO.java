package com.tys.legalbases.application.dtos;

public record PrecedenteDTO(
    Long id,
    Long jurisprudenciaOrigenId,
    Long jurisprudenciaDestinoId,
    String tipoRelacion,
    String contexto,
    String radicadoOrigen,
    String corteOrigen
) {}
