package com.tys.legalbases.domain.model;

/**
 * El efecto que declara una nota de la fuente oficial. Las siete clases son las que
 * aparecen de verdad en el corpus, medidas con este parser el 19 nov 2026 sobre la Ley
 * 1801 y el Decreto 768 —99 artículos con nota, 183 notas—: 65 {@code AMENDED}, 51
 * {@code UPHELD}, 36 {@code NOT_IN_FORCE}, 24 {@code SEE_RULING}, 4 {@code CONDITIONED},
 * 2 {@code UPHELD_EXCEPT} y 1 {@code NO_RULING}.
 *
 * <p>Cada valor existe porque cambia lo que el modelo puede citar del artículo.
 */
public enum NoteKind {

    /** Declarado INEXEQUIBLE: no está vigente. Sin ámbito, cae el artículo entero. */
    NOT_IN_FORCE,

    /** Declarado EXEQUIBLE con excepción de una expresión: parcialmente tumbado. */
    UPHELD_EXCEPT,

    /** Declarado EXEQUIBLE condicionalmente: vigente con una lectura que impone la Corte. */
    CONDITIONED,

    /** Declarado EXEQUIBLE: vigente, confirmado por la Corte. */
    UPHELD,

    /** La Corte se declaró INHIBIDA: no hay pronunciamiento de fondo. */
    NO_RULING,

    /** Modificado, adicionado o derogado por otra norma: el tenor está fuera del corpus. */
    AMENDED,

    /** "Ver Sentencia": remisión sin efecto declarado. */
    SEE_RULING
}
