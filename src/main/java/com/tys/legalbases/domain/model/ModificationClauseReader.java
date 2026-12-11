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
     * Donde acaba la cláusula y empieza el artículo transcrito: los dos puntos que lo abren.
     * Sin este corte, el art. 5 de la Ley 1774 devuelve la Ley 84 de 1989, que se cita
     * <em>dentro</em> del título que adiciona, y el art. 60 de la Ley 2197 la Ley 294 de 1996.
     */
    private static final Pattern TRANSCRIPTION =
            Pattern.compile(":|quedar[aá]n? as[ií]|del siguiente tenor", FLAGS);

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
     * Si el texto declara una cláusula, entendida o no: el verbo imperativo en cualquier parte.
     * Separa «este artículo no declara nada» de «declara algo que no supe leer», que es la
     * diferencia entre las dos cuentas del parte de siembra.
     */
    public static boolean declaresModification(String articleContent) {
        return Optional.ofNullable(articleContent)
                .map(ModificationClauseReader::oneLine)
                .filter(text -> VERB.matcher(text).find())
                .isPresent();
    }

    public static Optional<ModificationClause> read(String articleContent) {
        return Optional.ofNullable(articleContent)
                .map(ModificationClauseReader::oneLine)
                .flatMap(ModificationClauseReader::clauseIn);
    }

    private static String oneLine(String content) {
        return WHITESPACE.matcher(content).replaceAll(" ");
    }

    /** La cláusula es la frase que abre el artículo: del verbo al comienzo de lo transcrito. */
    private static Optional<ModificationClause> clauseIn(String text) {
        Matcher verb = VERB.matcher(text);
        return verb.find()
                ? targetOf(upToTranscription(text.substring(verb.end())), relationOf(verb.group()))
                : Optional.empty();
    }

    private static String upToTranscription(String afterVerb) {
        Matcher cut = TRANSCRIPTION.matcher(afterVerb);
        return cut.find() ? afterVerb.substring(0, cut.start()) : afterVerb;
    }

    private static Optional<ModificationClause> targetOf(String clause, String relationType) {
        Matcher article = ARTICLE.matcher(clause);
        return article.find()
                ? normTitleIn(upToNextArticle(clause.substring(article.end())))
                        .map(title -> new ModificationClause(relationType, title, article.group(1)))
                : Optional.empty();
    }

    /**
     * La norma destino va pegada a su designación. Si antes aparece otra designación, lo que
     * sigue ya es otra cita: en el art. 309 de la Ley 1437 es la Ley 1395 de 2010, que modificó
     * a la norma derogada y no es el destino.
     */
    private static String upToNextArticle(String afterArticle) {
        Matcher next = ARTICLE.matcher(afterArticle);
        return next.find() ? afterArticle.substring(0, next.start()) : afterArticle;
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
