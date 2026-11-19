package com.tys.legalbases.domain.model;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee las notas de vigencia que la fuente oficial dejó dentro de la prosa del artículo.
 *
 * <p>Hace falta porque el texto que se vectoriza es el {@code content} tal cual, y el
 * modelo no distingue la norma de la nota sobre la norma. El fallo del 19 nov 2026 escribió
 * del art. 220 que «esta sentencia fue declarada ejecutoria con excepción de cierta
 * expresión» —parafraseando mal su nota, que dice {@code (Declarado EXEQUIBLE, con
 * excepción de la expresión subrayada, ...)}— y salió del verificador como VERIFIED,
 * porque ese texto sí está en el corpus. Solo que ese texto no es la norma.
 *
 * <p>Que la nota del defecto observado sea EXEQUIBLE y no INEXEQUIBLE es la razón de que
 * aquí se clasifiquen las siete clases del corpus y no solo la inexequibilidad: mirar solo
 * INEXEQUIBLE no habría arreglado el caso reportado.
 *
 * <p>Es derivación pura del texto, sin columna ni tabla detrás, para que el dato no pueda
 * desincronizarse del artículo que lo produce.
 */
public final class ArticleSourceNotes {

    /** Un paréntesis que no cruza paréntesis; DOTALL por las notas partidas por salto de línea. */
    private static final Pattern PARENTHETICAL = Pattern.compile("\\(([^()]*)\\)", Pattern.DOTALL);

    private static final Pattern RULING = Pattern.compile("\\b([Cc]-\\d+)\\s+de\\s+(\\d{4})");

    private static final Pattern AMENDING_NORM = Pattern.compile(
            "\\b(Ley|Decreto|Acuerdo|Resoluci[oó]n|Circular)\\s+(\\d+)\\s+de\\s+(\\d{4})",
            Pattern.CASE_INSENSITIVE);

    /** El ámbito es lo que va delante del verbo que declara el efecto. */
    private static final Pattern SCOPE_END = Pattern.compile(
            "\\b(declarad[oa]s?|modificad[oa]s?|adicionad[oa]s?|derogad[oa]s?|corregid[oa]s?)\\b",
            Pattern.CASE_INSENSITIVE);

    private record Rule(Predicate<String> matches, NoteKind kind) {}

    /** El orden manda: "EXEQUIBLE, con excepción" no es una nota EXEQUIBLE. */
    private static final List<Rule> RULES = List.of(
            new Rule(upper -> upper.contains("EXCEPCI") && upholds(upper), NoteKind.UPHELD_EXCEPT),
            new Rule(ArticleSourceNotes::strikes, NoteKind.NOT_IN_FORCE),
            new Rule(upper -> upper.contains("CONDICIONALMENTE"), NoteKind.CONDITIONED),
            new Rule(upper -> upper.contains("INHIBID"), NoteKind.NO_RULING),
            new Rule(ArticleSourceNotes::upholds, NoteKind.UPHELD),
            new Rule(ArticleSourceNotes::amends, NoteKind.AMENDED),
            new Rule(upper -> upper.contains("SENTENCIA"), NoteKind.SEE_RULING));

    private ArticleSourceNotes() {
    }

    /** Las notas del artículo, en el orden en que aparecen en el texto. */
    public static List<SourceNote> in(String content) {
        return Optional.ofNullable(content)
                .map(PARENTHETICAL::matcher)
                .map(ArticleSourceNotes::notesFrom)
                .orElseGet(List::of);
    }

    private static List<SourceNote> notesFrom(Matcher matcher) {
        return matcher.results()
                .map(result -> noteOf(result.group(), result.group(1)))
                .flatMap(Optional::stream)
                .toList();
    }

    private static Optional<SourceNote> noteOf(String rawText, String inner) {
        return kindOf(inner).map(kind -> new SourceNote(
                rawText, kind, scopeOf(inner), referenceOf(kind, inner), determinable(kind, inner)));
    }

    /** Un paréntesis que no cae en ninguna de las siete clases no es una nota. */
    private static Optional<NoteKind> kindOf(String inner) {
        String upper = inner.toUpperCase(Locale.ROOT);
        return RULES.stream().filter(rule -> rule.matches().test(upper)).map(Rule::kind).findFirst();
    }

    /** "EXEQUBILE" es un erratón de la fuente, en el art. 205: las dos grafías van juntas. */
    private static boolean strikes(String upper) {
        return upper.contains("INEXEQUIBLE") || upper.contains("INEXEQUBILE");
    }

    /** Tolerar la grafía solo del lado que confirma dejaría leer como vigente lo tumbado. */
    private static boolean upholds(String upper) {
        return !strikes(upper)
                && (upper.contains("EXEQUIBLE") || upper.contains("EXEQUBILE"));
    }

    // "CORREGIDO POR" va anclado: "Corregidor" es un funcionario y sale 19 veces en el corpus.
    private static boolean amends(String upper) {
        return upper.contains("MODIFICAD") || upper.contains("ADICIONAD")
                || upper.contains("DEROGAD") || upper.contains("CORREGIDO POR");
    }

    private static String scopeOf(String inner) {
        return Optional.of(SCOPE_END.matcher(inner))
                .filter(Matcher::find)
                .map(matcher -> inner.substring(0, matcher.start()))
                .map(ArticleSourceNotes::trimmedScope)
                .orElse("");
    }

    private static String trimmedScope(String raw) {
        return raw.strip().replaceAll(",$", "").strip();
    }

    private static String referenceOf(NoteKind kind, String inner) {
        return switch (kind) {
            case AMENDED -> amendingNorm(inner);
            default -> ruling(inner);
        };
    }

    private static String ruling(String inner) {
        return Optional.of(RULING.matcher(inner))
                .filter(Matcher::find)
                .map(matcher -> matcher.group(1).toUpperCase(Locale.ROOT) + " de " + matcher.group(2))
                .orElse("");
    }

    private static String amendingNorm(String inner) {
        return Optional.of(AMENDING_NORM.matcher(inner))
                .filter(Matcher::find)
                .map(matcher -> canonical(matcher.group(1), matcher.group(2), matcher.group(3)))
                .orElse("");
    }

    /** La referencia canónica del proyecto: minúsculas, sin acentos, espacios simples. */
    private static String canonical(String type, String number, String year) {
        return withoutAccents(type).toLowerCase(Locale.ROOT) + " " + number + " de " + year;
    }

    private static boolean determinable(NoteKind kind, String inner) {
        return switch (kind) {
            case UPHELD_EXCEPT -> false;
            default -> !withoutAccents(inner).toLowerCase(Locale.ROOT).contains("subrayad");
        };
    }

    private static String withoutAccents(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
