package com.tys.legalbases.application.dtos;

import java.time.LocalDateTime;
import java.util.List;

public record LegalBaseDTO(
    Long id,
    String title,
    String description,
    String type,
    LocalDateTime publishedAt,
    String sourceUrl,
    List<NationalNormArticleDTO> articles,
    String tipo,
    String numero,
    Integer anio,
    String sector,
    String subtipo,
    String vigencia,
    String entidad,
    String materia,
    String articulos,
    // Al final: el orden posicional de lo que ya existia no se mueve. Nulo al
    // ingerir significa PENDIENTE_VALIDACION, que es lo unico honesto para lo que
    // entra por esa puerta. La autoridad del enumerado es
    // co.legaltech.conocimiento.ValidationStatus; aqui viaja como texto porque este
    // modulo no depende de plataforma.
    String validationStatus,
    // Tambien al final. La rama la decide el catalogador y el vocabulario lo declara el
    // bundle OKF; nula significa sin catalogar, que no es un error.
    String branchOfLaw
) {}
