package com.tys.legalbases.application.dtos;

import com.tys.legalbases.domain.model.SourceNote;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @param articleLabel  la designación tal como la publica la norma ("27",
 *                      "223A", "2.2.8.18.7.1"). Es lo que hay que leer.
 * @param articleNumber proyección legada: ordena, no identifica.
 * @param articleSuffix proyección legada; ver {@code articleNumber}.
 * @param sourceNotes   las notas de vigencia que la fuente dejó dentro del
 *                      {@code content}, derivadas de él. Vacío, nunca nulo.
 */
public record NationalNormArticleDTO(
        Long id,
        String articleLabel,
        Integer articleNumber,
        String articleSuffix,
        String title,
        String content,
        LocalDateTime createdAt,
        List<SourceNote> sourceNotes
) {
}
