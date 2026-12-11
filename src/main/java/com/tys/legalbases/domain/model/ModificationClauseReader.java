package com.tys.legalbases.domain.model;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee en el texto de un artículo la relación que declara sobre otra norma, si la declara.
 *
 * <p>El corpus ya trae estas cláusulas: 34 artículos de las 8 normas abren con una, seis de
 * ellas apuntando a la Ley 1801. No se adivina ninguna: una cláusula que no encaje entera
 * devuelve {@link Optional#empty()}, porque una arista inventada se lee como hecho jurídico
 * y nadie la puede desmentir.
 */
public final class ModificationClauseReader {

    private ModificationClauseReader() {}

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /**
     * Donde acaba la cláusula y empieza el artículo transcrito. Sin este corte, el art. 60 de
     * la Ley 2197 devuelve la Ley 294 de 1996, que se cita <em>dentro</em> de lo transcrito.
     */
    private static final Pattern TRANSCRIPTION =
            Pattern.compile("quedar[aá]n? as[ií]|del siguiente tenor|,\\s*as[ií]:", FLAGS);

    private static final Pattern VERB = Pattern.compile(
            "modif[ií]quese|modif[ií]case|adici[oó]nese|adici[oó]nense"
                    + "|der[oó]guese|der[oó]gase|sustit[uú]yase", FLAGS);

    private static final Pattern DEROGATION = Pattern.compile("der[oó]g(uese|ase)", FLAGS);

    /** La designación tal como la publica la norma; la letra del 264A es parte de ella. */
    private static final Pattern ARTICLE = Pattern.compile("(?i:art[ií]culos?)\\s+(\\d+[A-Z]?)");

    /**
     * La norma destino, exigiendo el conector de pertenencia: eso descarta «modificado
     * <em>por el</em> Decreto Ley 898 de 2017» del art. 64 de la Ley 2197, que no es la norma
     * modificada sino la que modificó a la modificadora.
     */
    private static final Pattern NORM = Pattern.compile(
            "\\b(?:de\\s+la|a\\s+la|del|al)\\s+(Ley|Decreto)\\s+(\\d+)\\s+de\\s+(\\d{4})\\b", FLAGS);

    /**
     * Si el texto declara una cláusula, entendida o no: el verbo imperativo en lo que queda
     * tras el corte. Separa «este artículo no declara nada» de «declara algo que no supe leer»,
     * que es la diferencia entre las dos cuentas del parte de siembra.
     */
    public static boolean declaresModification(String articleContent) {
        return Optional.ofNullable(articleContent)
                .map(ModificationClauseReader::upToTranscription)
                .filter(clause -> VERB.matcher(clause).find())
                .isPresent();
    }

    public static Optional<ModificationClause> read(String articleContent) {
        return Optional.ofNullable(articleContent)
                .map(ModificationClauseReader::upToTranscription)
                .flatMap(ModificationClauseReader::clauseIn);
    }

    private static String upToTranscription(String content) {
        String oneLine = WHITESPACE.matcher(content).replaceAll(" ");
        Matcher cut = TRANSCRIPTION.matcher(oneLine);
        return cut.find() ? oneLine.substring(0, cut.start()) : oneLine;
    }

    private static Optional<ModificationClause> clauseIn(String clause) {
        Matcher verb = VERB.matcher(clause);
        return verb.find()
                ? targetOf(clause.substring(verb.end()), relationOf(verb.group()))
                : Optional.empty();
    }

    private static Optional<ModificationClause> targetOf(String afterVerb, String relationType) {
        Matcher article = ARTICLE.matcher(afterVerb);
        return article.find()
                ? normTitleIn(afterVerb.substring(article.end()))
                        .map(title -> new ModificationClause(relationType, title, article.group(1)))
                : Optional.empty();
    }

    private static Optional<String> normTitleIn(String afterArticle) {
        Matcher norm = NORM.matcher(afterArticle);
        return norm.find()
                ? Optional.of(capitalized(norm.group(1)) + " " + norm.group(2) + " de " + norm.group(3))
                : Optional.empty();
    }

    private static String relationOf(String verb) {
        return DEROGATION.matcher(verb).matches() ? "deroga" : "modifica";
    }

    private static String capitalized(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase();
    }
}
