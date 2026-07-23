package com.tys.legalbases.application.dtos;

import java.time.LocalDateTime;
import java.util.List;

public record JurisprudenciaDTO(
    Long id,
    String corte,
    String sala,
    String radicado,
    LocalDateTime fecha,
    String ponente,
    String temaPrincipal,
    String tipoDecision,
    String textoCompleto,
    String resumen,
    String urlFuente,
    List<PrecedenteDTO> precedentes
) {}
