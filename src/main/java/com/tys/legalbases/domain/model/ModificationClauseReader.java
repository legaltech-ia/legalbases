package com.tys.legalbases.domain.model;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee la relación que un artículo declara sobre otra norma; la que no encaje entera, ninguna. */
public final class ModificationClauseReader {

    private ModificationClauseReader() {}

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /** Donde empieza el artículo transcrito: los dos puntos que lo abren. */
    private static final Pattern TRANSCRIPTION =
            Pattern.compile(":|quedar[aá]n? as[ií]|del siguiente tenor", FLAGS);

    private static final Pattern VERB = Pattern.compile(
            "modif[ií]quese|modif[ií]case|adici[oó]nese|adici[oó]nense"
                    + "|der[oó]guese|der[oó]gase|sustit[uú]yase", FLAGS);

    private static final Pattern DEROGATION = Pattern.compile("der[oó]g(uese|ase)", FLAGS);

    /** La designación tal como la publica la norma: la letra del 264A entra, el punto del 2.2.8 no. */
    private static final Pattern ARTICLE =
            Pattern.compile("(?i:art[ií]culos?)\\s+(\\d+[A-Z]?)(?!\\.\\d)");

    /** El alcance parcial que una derogatoria puede nombrar: «el inciso 5 del artículo 35». */
    private static final Pattern PARTIAL_SCOPE = Pattern.compile(
            "\\b(incisos?|numerales?|par[aá]grafos?|literales?|expresi[oó]n(es)?|apartes?)\\b", FLAGS);

    /** La norma destino exige el conector de pertenencia, que descarta «modificado por el X». */
    private static final Pattern NORM = Pattern.compile(
            "\\b(?:de\\s+la|a\\s+la|del|al)\\s+(Ley|Decreto)\\s+(\\d+)\\s+de\\s+(\\d{4})\\b", FLAGS);

    /** Separa «no declara nada» de «declara algo que no supe leer»: las dos cuentas del parte. */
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
        return article.find() && !partialDerogation(relationType, clause.substring(0, article.start()))
                ? normTitleIn(upToNextArticle(clause.substring(article.end())))
                        .map(title -> new ModificationClause(relationType, title, article.group(1)))
                : Optional.empty();
    }

    /** La norma destino va pegada a su designación: tras otra designación ya es otra cita. */
    private static String upToNextArticle(String afterArticle) {
        Matcher next = ARTICLE.matcher(afterArticle);
        return next.find() ? afterArticle.substring(0, next.start()) : afterArticle;
    }

    /** Derogar un inciso no deroga el artículo, y el nodo «derogado» diría que no se cite. */
    private static boolean partialDerogation(String relationType, String beforeArticle) {
        return "deroga".equals(relationType) && PARTIAL_SCOPE.matcher(beforeArticle).find();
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
