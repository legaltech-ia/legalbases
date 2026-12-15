package com.tys.legalbases.domain.model;

/**
 * Una nota que la fuente oficial dejó dentro de la prosa del artículo.
 *
 * @param rawText           el paréntesis verbatim, paréntesis incluidos y con su salto de
 *                          línea si lo trae. Es lo que permite sacar la nota del texto sin
 *                          volver a parsearlo donde se consume.
 * @param kind              el efecto que declara.
 * @param scope             el ámbito que nombra la nota ("Parágrafo 3", "Numeral 13",
 *                          "Expresión subrayada"), o vacío cuando no nombra ninguno: y
 *                          entonces el efecto es sobre el artículo entero.
 * @param reference         la sentencia como {@code C-225 de 2017}, o, para
 *                          {@link NoteKind#AMENDED}, la norma que modifica en la referencia
 *                          canónica del proyecto: {@code ley 2000 de 2019}.
 * @param scopeDeterminable falso cuando el ámbito se apoya en un subrayado que el texto
 *                          plano no conserva. Entonces se sabe que el artículo está
 *                          parcialmente tocado y no se puede saber en qué palabras: eso
 *                          solo está en la sentencia.
 */
public record SourceNote(
        String rawText,
        NoteKind kind,
        String scope,
        String reference,
        boolean scopeDeterminable
) {
}
