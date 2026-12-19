package com.tys.legalbases.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Los valores de estas pruebas son verbatim del corpus del host: 99 de los 332 artículos
 * traen nota, 183 notas de siete clases, y el artículo 134 trae trece. El porqué está en
 * el javadoc de {@link ArticleSourceNotes}.
 */
class ArticleSourceNotesTest {

    /** El art. 220, el defecto observado: la nota empieza por EXEQUIBLE y tumba parte. */
    private static final String NOTE_220 = "(Declarado EXEQUIBLE, con excepción de la "
            + "expresión subrayada, mediante Sentencia de la Corte Constitucional C-225 de 2017)";
    private static final String ART_220 =
            "La carga de la prueba corresponde al infractor. " + NOTE_220;

    /** Artículo entero tumbado: la nota no nombra ámbito. 30 del corpus son así. */
    private static final String WHOLE_ARTICLE_STRUCK =
            "Las movilizaciones sociales terrestres. (Declarado INEXEQUIBLE mediante "
            + "Sentencia de la Corte Constitucional C-223 de 2017)";

    /** Partida por un salto de línea, como está en el art. 140. */
    private static final String SPLIT_BY_NEWLINE =
            "Texto. (Declarado EXEQUIBLE mediante Sentencia de la Corte\n"
            + "Constitucional C-211 de 2017)";

    @Test
    void anExequibleNoteWithAnExceptionIsNotAnUpheldNote() {
        SourceNote note = ArticleSourceNotes.in(ART_220).getFirst();
        assertThat(note.kind()).isEqualTo(NoteKind.UPHELD_EXCEPT);
        assertThat(note.reference()).isEqualTo("C-225 de 2017");
        assertThat(note.scopeDeterminable()).isFalse();
        assertThat(note.rawText()).isEqualTo(NOTE_220);
    }

    @Test
    void aNoteWithoutScopeStrikesTheWholeArticle() {
        SourceNote note = ArticleSourceNotes.in(WHOLE_ARTICLE_STRUCK).getFirst();
        assertThat(note.kind()).isEqualTo(NoteKind.NOT_IN_FORCE);
        assertThat(note.scope()).isEmpty();
        assertThat(note.reference()).isEqualTo("C-223 de 2017");
    }

    /** Review Focus 1: si el salto de línea rompe el patrón, se pierden notas en silencio. */
    @Test
    void aNoteSplitByANewlineStillParses() {
        assertThat(ArticleSourceNotes.in(SPLIT_BY_NEWLINE)).hasSize(1);
        assertThat(ArticleSourceNotes.in(SPLIT_BY_NEWLINE).getFirst().reference())
                .isEqualTo("C-211 de 2017");
    }

    @ParameterizedTest(name = "{1}: {0}")
    @CsvSource(delimiter = '|', value = {
        "(Parágrafo 3, declarado INEXEQUIBLE mediante Sentencia de la Corte Consitucional C-281 de 2017)|NOT_IN_FORCE|Parágrafo 3|C-281 de 2017|true",
        "(Inciso segundo declarado INEXEQUIBLE mediante Sentencia de la Corte Constitucional C-286 de 2017)|NOT_IN_FORCE|Inciso segundo|C-286 de 2017|true",
        "(Expresión subrayada, declarada INEXEQUIBLE mediante Sentencia de la Corte Constitucional C-334 de 2017)|NOT_IN_FORCE|Expresión subrayada|C-334 de 2017|false",
        "(Expresiones subrayadas, declaradas INEXEQUIBLES mediante Sentencia de la Corte Constitucional C-253 de 2019)|NOT_IN_FORCE|Expresiones subrayadas|C-253 de 2019|false",
        "(Parágrafo 2, declarado EXEQUIBLE CONDICIONALMENTE, mediante Sentencia de la Corte Constitucional C-212 de 2017)|CONDITIONED|Parágrafo 2|C-212 de 2017|true",
        "(Expresiones subrayadas, declaradas INHIBIDAS para emitir un pronunciamiento, mediante Sentencia de la Corte Constitucional C-489 de 2019)|NO_RULING|Expresiones subrayadas|C-489 de 2019|false",
        "(Declarado EXEQUIBLE mediante Sentencia de la Corte Constitucional C-211 de 2017)|UPHELD||C-211 de 2017|true",
        "(Expresión subrayada, declarada EXEQUIBLE mediante Sentencia de la Corte Constitucional C-489 de 2019)|UPHELD|Expresión subrayada|C-489 de 2019|false",
        "(Numeral 13, adicionado por el Art. 3 de la Ley 2000 de 2019)|AMENDED|Numeral 13|ley 2000 de 2019|true",
        "(Parágrafo 2, modificado por el Art. 3 de la Ley 2000 de 2019)|AMENDED|Parágrafo 2|ley 2000 de 2019|true",
        "(Modificado por el Art. 40 de la Ley 2197 de 2022)|AMENDED||ley 2197 de 2022|true",
        "(Ver Sentencia de la Corte Consitucional C-472 de 2019)|SEE_RULING||C-472 de 2019|true"})
    void everyShapeInTheCorpusIsClassified(
            String raw, NoteKind kind, String scope, String reference, boolean determinable) {
        SourceNote note = ArticleSourceNotes.in("Texto. " + raw).getFirst();
        assertThat(note.kind()).isEqualTo(kind);
        assertThat(note.scope()).isEqualTo(scope == null ? "" : scope);
        assertThat(note.reference()).isEqualTo(reference);
        assertThat(note.scopeDeterminable()).isEqualTo(determinable);
        assertThat(note.rawText()).isEqualTo(raw);
    }

    /**
     * "EXEQUBILE" está así en la fuente, en el art. 205 —el de las competencias del
     * inspector—. Un erratón de la fuente no puede hacer que la nota se quede dentro de la
     * norma, que es justo el defecto que esta clase existe para cerrar.
     */
    @Test
    void aTransposedExequibleStillParses() {
        SourceNote note = ArticleSourceNotes.in("Texto. (Declarado EXEQUBILE mediante "
                + "Sentencia de la Corte Constitucional C-349 de 2017)").getFirst();
        assertThat(note.kind()).isEqualTo(NoteKind.UPHELD);
        assertThat(note.reference()).isEqualTo("C-349 de 2017");
    }

    /**
     * El art. 27 trae "Expresion REVISADA", un verbo que no está en ninguna de las siete
     * clases. Un paréntesis que cita una sentencia de la Corte es siempre una nota de la
     * fuente, nunca texto de la norma: se clasifica como remisión, que es lo único que
     * puede afirmarse sin leer la sentencia.
     */
    @Test
    void aParentheticalCitingARulingIsAlwaysANote() {
        SourceNote note = ArticleSourceNotes.in("Texto. (Expresion REVISADA, mediante "
                + "Sentencia de la Corte Constitucional C-211 de 2017)").getFirst();
        assertThat(note.kind()).isEqualTo(NoteKind.SEE_RULING);
        assertThat(note.reference()).isEqualTo("C-211 de 2017");
    }

    /**
     * El único error de clasificación que puede anular un fallo firmado: dar por vigente
     * lo que la Corte tumbó. "INEXEQUIBLE" contiene "EXEQUIBLE", así que una nota que
     * tumbe con excepciones no puede caer en la clase de las confirmadas.
     */
    @Test
    void anInexequibleNoteIsNeverReadAsUpheld() {
        assertThat(ArticleSourceNotes.in("Texto. (Declarado INEXEQUIBLE, con excepción del "
                + "parágrafo 1, mediante Sentencia de la Corte Constitucional C-223 de 2017)")
                .getFirst().kind()).isEqualTo(NoteKind.NOT_IN_FORCE);
    }

    /**
     * El Decreto 555 de 2017 es el de yerratas de la Ley 1801 y corrige quince artículos,
     * uno de ellos el 140 —el que cita el fallo del piloto—. Una corrección de la fuente
     * es una nota sobre la norma, igual que una modificación: si no se reconoce, se queda
     * dentro del texto y el defecto sobrevive donde más importa.
     */
    @Test
    void aCorrectionByAnotherNormIsAnAmendment() {
        SourceNote note = ArticleSourceNotes.in(
                "Texto. (Corregido por el Art. 11 del Decreto 555 de 2017)").getFirst();
        assertThat(note.kind()).isEqualTo(NoteKind.AMENDED);
        assertThat(note.reference()).isEqualTo("decreto 555 de 2017");
    }

    /** "Corregidor" es un funcionario y aparece 19 veces: no puede disparar la corrección. */
    @Test
    void theCorregidorOfficialIsNotACorrectionNote() {
        assertThat(ArticleSourceNotes.in(
                "El alcalde o su delegado (el Corregidor del municipio) conocera del caso."))
                .isEmpty();
    }

    /**
     * El erratón simétrico del de la fuente: si se tolera "EXEQUBILE" hay que tolerar
     * "INEXEQUBILE", o una norma tumbada se lee como vigente —el único error de
     * clasificación que puede anular un fallo firmado—.
     */
    @Test
    void aTransposedInexequibleIsNeverReadAsUpheld() {
        assertThat(ArticleSourceNotes.in("Texto. (Declarado INEXEQUBILE mediante Sentencia "
                + "de la Corte Constitucional C-223 de 2017)").getFirst().kind())
                .isEqualTo(NoteKind.NOT_IN_FORCE);
    }

    /** Review Focus 3: el art. 134 trae trece; salen todas y en orden. */
    @Test
    void severalNotesInOneArticleAllComeOutInOrder() {
        String content = "Texto. "
                + "(Declarado EXEQUIBLE mediante Sentencia de la Corte Constitucional C-211 de 2017) "
                + "(Numeral 13, adicionado por el Art. 3 de la Ley 2000 de 2019) "
                + "(Ver Sentencia de la Corte Constitucional C-472 de 2019)";
        assertThat(ArticleSourceNotes.in(content))
                .extracting(SourceNote::kind)
                .containsExactly(NoteKind.UPHELD, NoteKind.AMENDED, NoteKind.SEE_RULING);
    }

    /** Review Focus 2: lo que no se reconoce no es una nota y no se toca. */
    @ParameterizedTest
    @ValueSource(strings = {
            "Texto con una aclaracion (como esta) en medio.",
            "Texto. (Reglamentado por el Decreto 1070 de 2015)",
            "Texto sin parentesis."})
    void anUnknownParentheticalIsNotANote(String content) {
        assertThat(ArticleSourceNotes.in(content)).isEmpty();
    }

    /** Review Focus 5: un artículo a medias no tumba el mapeo de la norma entera. */
    @ParameterizedTest
    @NullAndEmptySource
    void nullOrBlankContentIsNotAFailure(String content) {
        assertThat(ArticleSourceNotes.in(content)).isEmpty();
    }
}
