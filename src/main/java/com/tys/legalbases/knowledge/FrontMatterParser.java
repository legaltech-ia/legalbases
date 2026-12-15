package com.tys.legalbases.knowledge;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Interprets ----delimited front matter in Markdown, and pure-YAML artifacts
 * (brain.yaml, maquinas-estado.yaml, ...) where the whole document is the
 * structure. Knows only the OKF structural contract keys (concept_id, title,
 * type, brain, workspace, ai_enabled, last_verified, version, links_to) —
 * never business field names.
 */
@Component
public class FrontMatterParser {

    private static final String DELIMITER = "---";
    private final Yaml yaml = BundleYaml.reader();

    private record DelimitedFrontMatter(Map<String, Object> frontMatter, String body) {
    }

    public ParsedArtifact parse(String rawContent, Path relativePath) {
        String normalized = rawContent.replace("\r\n", "\n");
        Optional<DelimitedFrontMatter> delimited = readDelimitedFrontMatter(normalized);

        Map<String, Object> effective = delimited
                .map(DelimitedFrontMatter::frontMatter)
                .filter(frontMatter -> !frontMatter.isEmpty())
                .orElseGet(() -> readWholeDocumentAsYaml(normalized));
        String body = delimited.map(DelimitedFrontMatter::body).orElse(normalized);

        String slugFromPath = slugFrom(relativePath);
        String conceptId = firstNonBlank(str(effective.get("concept_id")), slugFromPath);
        String title = firstNonBlank(str(effective.get("title")), str(effective.get("name")), relativePath.getFileName().toString());
        String conceptType = firstNonBlank(str(effective.get("type")), inferTypeFromPath(relativePath));
        String brainId = firstNonBlank(str(effective.get("brain")), inferBrainFromPath(relativePath));
        String workspaceType = firstNonBlank(str(effective.get("workspace")), "global");
        boolean iaEnabled = Boolean.TRUE.equals(effective.get("ai_enabled"));
        LocalDate lastVerified = effective.get("last_verified") != null
                ? LocalDate.parse(String.valueOf(effective.get("last_verified"))) : null;
        String version = str(effective.get("version"));

        return new ParsedArtifact(conceptId, title, conceptType, brainId, workspaceType,
                iaEnabled, lastVerified, version, effective, body, linksOf(effective));
    }

    /** Present only when both "---" delimiters exist; malformed YAML inside them still throws. */
    private Optional<DelimitedFrontMatter> readDelimitedFrontMatter(String normalized) {
        return Optional.of(normalized)
                .filter(content -> content.startsWith(DELIMITER))
                .map(content -> content.indexOf("\n" + DELIMITER, DELIMITER.length()))
                .filter(closeIdx -> closeIdx >= 0)
                .map(closeIdx -> new DelimitedFrontMatter(
                        asMap(yaml.load(normalized.substring(DELIMITER.length(), closeIdx).trim())),
                        normalized.substring(closeIdx + ("\n" + DELIMITER).length()).stripLeading()));
    }

    /**
     * No "---" front matter found: could be a pure-YAML artifact (brain.yaml, maquinas-estado.yaml)
     * or plain prose (a README with no structured metadata) — a document with no front matter and
     * non-YAML content is still a valid "document" node, not an error. Only YAMLException is caught
     * here (not Exception) so malformed front matter inside "---" delimiters still throws and
     * surfaces as a real sync error instead of being silently absorbed as "just another document".
     */
    private Map<String, Object> readWholeDocumentAsYaml(String normalized) {
        try {
            return asMap(yaml.load(normalized));
        } catch (YAMLException e) {
            return new LinkedHashMap<>();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object loaded) {
        return Optional.ofNullable(loaded)
                .filter(Map.class::isInstance)
                .map(value -> (Map<String, Object>) value)
                .orElseGet(LinkedHashMap::new);
    }

    private String slugFrom(Path relativePath) {
        return relativePath.toString()
                .replace('\\', '/')
                .replaceAll("\\.(md|yaml|yml)$", "")
                .replaceAll("/index$", "")
                .replaceAll("[^a-zA-Z0-9]+", "-")
                .replaceAll("^-|-$", "")
                .toLowerCase();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> linksOf(Map<String, Object> frontMatter) {
        return Optional.ofNullable(frontMatter.get("links_to"))
                .filter(List.class::isInstance)
                .map(links -> ((List<?>) links).stream()
                        .filter(item -> item instanceof Map)
                        .map(item -> (Map<String, Object>) item)
                        .toList())
                .orElse(List.of());
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String firstNonBlank(String... candidates) {
        return Strings.firstNonBlank(candidates).orElse("");
    }

    // Order matters: first matching rule wins, mirroring the original ladder.
    private static final List<Map.Entry<Predicate<String>, String>> TYPE_RULES = List.of(
            typeRule(p -> p.contains("/maquinas-estado"), "state-machine"),
            typeRule(p -> p.contains("/checklists/"), "checklist"),
            typeRule(p -> p.contains("/formatos/"), "formato"),
            typeRule(p -> p.contains("/normas/"), "norma"),
            typeRule(p -> p.contains("/fallos/"), "ruling-template"),
            typeRule(p -> p.endsWith("brain.yaml"), "brain"),
            typeRule(p -> p.endsWith("workspace.yaml") || p.endsWith("workspace-config.yaml")
                    || p.endsWith("oficina.yaml") || p.endsWith("oficina-config.yaml"), "workspace-config"),
            typeRule(p -> p.contains("/plantillas/"), "plantilla"),
            typeRule(p -> p.endsWith("professional-role.yaml"), "role-profile"),
            typeRule(p -> p.endsWith("inspector.yaml"), "inspector-config")
    );

    private static Map.Entry<Predicate<String>, String> typeRule(Predicate<String> test, String type) {
        return Map.entry(test, type);
    }

    private String inferTypeFromPath(Path relativePath) {
        String p = relativePath.toString().replace('\\', '/');
        return TYPE_RULES.stream()
                .filter(rule -> rule.getKey().test(p))
                .findFirst()
                .map(Map.Entry::getValue)
                .orElse("document");
    }

    private String inferBrainFromPath(Path relativePath) {
        String[] parts = relativePath.toString().replace('\\', '/').split("/");
        return parts.length >= 2 && "brains".equals(parts[0]) ? parts[1] : "global";
    }
}
